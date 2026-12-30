// SPDX-License-Identifier: AGPL-3.0-or-later
// Portado para Java em 2026-12-30 de redmi-buds-bar (ChristianVeneko), que portou do Gadgetbridge
// (Copyright (C) 2024 Jonathan Gobbo e colaboradores do Gadgetbridge). Veja o arquivo NOTICE.
package app.fonebuds8.proto;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

/** Conversa com o fone por um canal ja aberto. Nao depende do Android, pra poder ser testada fora dele. */
public final class Fone {
    public interface Canal {
        InputStream entrada() throws IOException;
        OutputStream saida() throws IOException;
        void fecha();
    }

    public interface Ouvinte {
        void mudou(Fone f);
        void caiu(Fone f, String motivo);
        void linha(String texto);
    }

    /** Configuracoes lidas ao conectar: modo/forca, som, gestos, ligacao dupla e outras so pro diagnostico. */
    public static final int[] BASICAS = {0x0B, 0x07};
    public static final int[] TODAS = {0x0B, 0x07, 0x02, 0x0A, 0x06, 0x04, 0x03, 0x25, 0x29, 0x37, 0x0C, 0x3B};

    public final Estado estado = new Estado();
    private final Canal canal;
    private final Ouvinte ouvinte;
    private final Object trava = new Object();
    private OutputStream saida;
    private int seq;
    private volatile boolean vivo, fechado;
    private boolean desafioRespondido, confirmouNos, autenticado;
    private int esperaSeq = -1, esperaCodigo = -1;
    private Quadro resposta;

    public Fone(Canal canal, Ouvinte ouvinte) {
        this.canal = canal;
        this.ouvinte = ouvinte;
    }

    public boolean vivo() { return vivo; }

    /** Autentica. Devolve false se o canal nao respondeu como um Redmi Buds. */
    public boolean abre(long limiteMs) throws IOException {
        final InputStream entrada = canal.entrada();
        saida = canal.saida();
        vivo = true;
        Thread t = new Thread(new Runnable() {
            @Override public void run() { le(entrada); }
        }, "leitor-fone");
        t.setDaemon(true);
        t.start();

        byte[] pedido = new byte[17];
        pedido[0] = 1;
        System.arraycopy(Autenticacao.desafio(), 0, pedido, 1, 16);
        long fim = agora() + limiteMs;
        boolean ok = false;
        while (vivo && agora() < fim) {
            if (pede(Quadro.DESAFIO, pedido, Math.min(2500, fim - agora())) != null) {
                ok = true;
                break;
            }
        }
        if (ok) {
            manda(new Quadro(Quadro.PEDIDO, Quadro.CONFIRMA, 0, proxima(), new byte[] {1, 0}));
            synchronized (trava) {
                while (vivo && !autenticado && agora() < fim) espera(fim - agora());
                // Se o fone aceitou a nossa confirmacao e ja recebeu a resposta dele, da pra seguir.
                ok = autenticado || (desafioRespondido && confirmouNos);
            }
        }
        if (!ok && vivo) {
            linha("autenticacao nao terminou; tentando ler sem ela");
        }
        // Alguns modelos respondem sem autenticacao; a leitura e que decide se o canal serve.
        return vivo && atualiza();
    }

    /** Le bateria, modo e som. */
    public boolean atualiza() {
        boolean leu = pede(Quadro.INFO, TUDO, 2500) != null;
        if (!leu) return false;
        pede(Quadro.SITUACAO, TUDO, 2000);
        for (int c : BASICAS) leConfig(c);
        ouvinte.mudou(this);
        return true;
    }

    private static final byte[] TUDO = {-1, -1, -1, -1};

    public boolean leConfig(int c) {
        return pede(Quadro.LE, new byte[] {0, (byte) c}, 1500) != null;
    }

    /** Troca o modo e so devolve true quando o proprio fone informa o modo novo. */
    public boolean modo(int m) {
        pede(Quadro.RUIDO, new byte[] {2, 4, (byte) m}, 2000);
        boolean ok = confirma(m);
        if (!ok && vivo) {
            linha("modo nao confirmado pelo comando de ruido; tentando pela configuracao");
            int f = m == Estado.CANCELA ? estado.forcaCancela : m == Estado.AMBIENTE ? estado.forcaAmbiente : 0;
            grava(new byte[] {4, 0, 0x0B, (byte) m, (byte) Math.max(0, f)});
            ok = confirma(m);
        }
        if (vivo) leConfig(0x0B);
        ouvinte.mudou(this);
        return ok && vivo;
    }

    /** O aviso do fone costuma chegar logo; a leitura da situacao e quem decide. */
    private boolean confirma(int m) {
        long fim = agora() + 1200;
        synchronized (trava) {
            while (vivo && estado.modo != m && agora() < fim) espera(fim - agora());
        }
        if (vivo) pede(Quadro.SITUACAO, TUDO, 2000);
        return vivo && estado.modo == m;
    }

    public boolean forca(int modo, int f) {
        if (!grava(new byte[] {4, 0, 0x0B, (byte) modo, (byte) f})) return false;
        leConfig(0x0B);
        ouvinte.mudou(this);
        return (modo == Estado.CANCELA ? estado.forcaCancela : estado.forcaAmbiente) == f;
    }

    public boolean som(int preset) {
        if (!grava(new byte[] {3, 0, 0x07, (byte) preset})) return false;
        leConfig(0x07);
        ouvinte.mudou(this);
        return estado.som == preset;
    }

    /** lado: 1 esquerdo, 2 direito, 3 os dois. */
    public boolean apita(int lado) {
        grava(new byte[] {4, 0, 9, 0, 3});
        return grava(new byte[] {4, 0, 9, 1, (byte) lado});
    }

    public boolean paraDeApitar() { return grava(new byte[] {4, 0, 9, 0, 3}); }

    private boolean grava(byte[] d) {
        Quadro r = pede(Quadro.GRAVA, d, 2000);
        return r != null && r.status == 0;
    }

    public void fecha() {
        fechado = true;
        vivo = false;
        canal.fecha();
        synchronized (trava) { trava.notifyAll(); }
    }

    // ---- por dentro ----

    private static long agora() { return System.nanoTime() / 1000000L; }

    private void espera(long ms) {
        try {
            trava.wait(Math.max(1, ms));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            vivo = false;
        }
    }

    private int proxima() {
        synchronized (trava) { return seq++ & 0xFF; }
    }

    /** Um pedido por vez: quem chama e sempre a mesma linha de trabalho. */
    private Quadro pede(int codigo, byte[] dados, long ms) {
        if (!vivo) return null;
        int s = proxima();
        synchronized (trava) {
            resposta = null;
            esperaSeq = s;
            esperaCodigo = codigo;
        }
        manda(new Quadro(Quadro.PEDIDO, codigo, 0, s, dados));
        long fim = agora() + ms;
        synchronized (trava) {
            while (vivo && resposta == null && agora() < fim) espera(fim - agora());
            Quadro r = resposta;
            esperaSeq = esperaCodigo = -1;
            if (r == null) linha("sem resposta ao pedido " + Integer.toHexString(codigo));
            return r;
        }
    }

    private void manda(Quadro q) {
        byte[] b = q.bytes();
        linha("> " + Quadro.hex(b));
        try {
            synchronized (this) {
                saida.write(b);
                saida.flush();
            }
        } catch (IOException e) {
            cai(e);
        }
    }

    private void le(InputStream in) {
        Quadro.Leitor leitor = new Quadro.Leitor();
        byte[] b = new byte[1024];
        try {
            while (!fechado) {
                int n = in.read(b);
                if (n < 0) throw new IOException("canal fechado pelo fone");
                linha("< " + Quadro.hex(java.util.Arrays.copyOf(b, n)));
                for (Quadro q : leitor.recebe(b, n)) trata(q);
            }
        } catch (IOException e) {
            cai(e);
        }
    }

    private void cai(IOException e) {
        boolean avisar = vivo && !fechado;
        vivo = false;
        synchronized (trava) { trava.notifyAll(); }
        canal.fecha();
        if (avisar) {
            linha("canal caiu: " + e.getMessage());
            ouvinte.caiu(this, String.valueOf(e.getMessage()));
        }
    }

    private void trata(Quadro q) {
        boolean novidade = false;
        synchronized (trava) {
            switch (q.codigo) {
                case Quadro.INFO:
                    estado.info(q.dados);
                    break;
                case Quadro.SITUACAO:
                    estado.situacao(q.dados);
                    break;
                case Quadro.AVISO:
                    estado.aviso(q.dados);
                    novidade = true;
                    break;
                case Quadro.LE:
                    estado.config(q.dados, false);
                    break;
                case Quadro.AVISO_CONFIG:
                    estado.config(q.dados, true);
                    novidade = true;
                    break;
                case Quadro.CONFIRMA:
                    if (q.ehPedido()) autenticado = true; else confirmouNos = true;
                    break;
                default:
                    break;
            }
            if (q.tipo == Quadro.RESPOSTA && q.seq == esperaSeq && q.codigo == esperaCodigo) resposta = q;
            trava.notifyAll();
        }
        if (q.ehPedido()) {
            if (q.codigo == Quadro.DESAFIO && q.dados.length >= 17) {
                byte[] r = new byte[17];
                r[0] = 1;
                System.arraycopy(Autenticacao.resposta(java.util.Arrays.copyOfRange(q.dados, 1, 17)), 0, r, 1, 16);
                manda(new Quadro(Quadro.RESPOSTA, Quadro.DESAFIO, 0, q.seq, r));
                synchronized (trava) {
                    desafioRespondido = true;
                    trava.notifyAll();
                }
            } else if (q.codigo == Quadro.CONFIRMA) {
                manda(new Quadro(Quadro.RESPOSTA, Quadro.CONFIRMA, 0, q.seq, new byte[] {1}));
            } else if (novidade) {
                manda(new Quadro(Quadro.RESPOSTA, q.codigo, 0, q.seq, new byte[0]));
            }
        }
        if (novidade) ouvinte.mudou(this);
    }

    private void linha(String s) { ouvinte.linha(s); }
}
