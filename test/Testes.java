// SPDX-License-Identifier: AGPL-3.0-or-later
// Quadros gravados de um REDMI Buds 8 de verdade, publicados em redmi-buds-bar (Fixtures.swift, AGPL-3.0-or-later). Veja NOTICE.
import app.fonebuds8.proto.*;
import java.io.*;
import java.util.*;

public class Testes {
    static int feitos;
    static void ok(boolean c, String nome) {
        if (!c) throw new AssertionError("FALHOU: " + nome);
        feitos++;
        System.out.println("ok  " + nome);
    }
    static byte[] h(String s) {
        byte[] b = new byte[s.length() / 2];
        for (int i = 0; i < b.length; i++) b[i] = (byte) Integer.parseInt(s.substring(2 * i, 2 * i + 2), 16);
        return b;
    }
    static Quadro um(String s) {
        List<Quadro> l = new Quadro.Leitor().recebe(h(s), s.length() / 2);
        if (l.size() != 1) throw new AssertionError("esperava 1 quadro em " + s);
        return l.get(0);
    }
    static final String INFO = "fedcba0402003c00020d005245444d49204275647320380501520252020503271750f30204010205000407dede4f020800020900020a01020b01020d01020e03020f01ef";
    static final String[] REAIS = {
        "fedcbac4500012000167c6697351ff4aec29cdbaabf2fbe346ef", "fedcba0450001300000112953ffa34f0b875cd3b6850b974856cef",
        "fedcbac4510003010100ef", "fedcba04510003000101ef", "fedcbac05000125d0100000000000000000000000000000000ef",
        "fedcba04500013005d01bca5905bc849392e7bf9fdcdc570ef77ef", "fedcbac05100035e0100ef", "fedcba04510003005e01ef",
        "fedcbac402000502ffffffffef", INFO, "fedcbac70e0006600400dede4fef", "fedcbac70e00066804005f5effef",
        "fedcbac40800040a020400ef", "fedcbac40800040b020401ef", "fedcbac40800040d020402ef", "fedcbac70e000470020400ef",
        "fedcbac7f400067104000b0000ef", "fedcbac4f30005100002000aef",
        "fedcba04f30019001011000201010102030303060604080805000004000a0606ef", "fedcbac4f20007110500020402ffef", "fedcba04f200020011ef"};

    /** Fone de mentira. tipo: normal, mudo (canal ocupado por outro protocolo), semAuth, teimoso (nao troca o modo). */
    static class Falso implements Fone.Canal {
        final String tipo;
        final PipedInputStream doFone = new PipedInputStream(65536), proFone = new PipedInputStream(65536);
        final PipedOutputStream saiFone, saiApp;
        int modo = 0, som = 0x15, forca = 0; volatile boolean fechado; boolean respostaCerta; int seqF = 0x5d;
        List<String> visto = new ArrayList<>();
        Falso(String tipo) throws IOException {
            this.tipo = tipo; saiFone = new PipedOutputStream(doFone); saiApp = new PipedOutputStream(proFone);
            Thread t = new Thread(() -> { try { roda(); } catch (IOException e) { } }); t.setDaemon(true); t.start();
        }
        public InputStream entrada() { return doFone; }
        public OutputStream saida() { return saiApp; }
        public void fecha() { fechado = true; try { saiFone.close(); proFone.close(); } catch (IOException e) { } }
        void manda(byte[] b) throws IOException { // em pedacos, como no Bluetooth
            for (int i = 0; i < b.length; i += 5) { saiFone.write(b, i, Math.min(5, b.length - i)); saiFone.flush(); }
        }
        void resp(Quadro q, String d) throws IOException { manda(new Quadro(4, q.codigo, 0, q.seq, h(d)).bytes()); }
        void roda() throws IOException {
            Quadro.Leitor l = new Quadro.Leitor(); byte[] b = new byte[256];
            byte[] desafio = new byte[16]; new Random(7).nextBytes(desafio);
            while (true) {
                int n = proFone.read(b); if (n < 0) return;
                for (Quadro q : l.recebe(b, n)) {
                    visto.add(Quadro.hex(q.bytes()));
                    if (tipo.equals("mudo")) { manda(h("03010003" + "2b677d")); continue; }
                    boolean auth = q.codigo == 0x50 || q.codigo == 0x51;
                    if (auth && tipo.equals("semAuth")) continue;
                    if (q.codigo == 0x50 && q.ehPedido()) {
                        resp(q, "01" + Quadro.hex(Autenticacao.resposta(Arrays.copyOfRange(q.dados, 1, 17))));
                    } else if (q.codigo == 0x51 && q.ehPedido()) {
                        resp(q, "01"); manda(new Quadro(0xC0, 0x50, 0, seqF++, h("01" + Quadro.hex(desafio))).bytes());
                    } else if (q.codigo == 0x50) {
                        respostaCerta = Arrays.equals(Arrays.copyOfRange(q.dados, 1, 17), Autenticacao.resposta(desafio));
                        if (respostaCerta) manda(new Quadro(0xC0, 0x51, 0, seqF++, h("0100")).bytes());
                    } else if (!q.ehPedido()) { continue;
                    } else if (!respostaCerta && !tipo.equals("semAuth")) { continue;
                    } else if (q.codigo == 0x02) { resp(q, INFO.substring(18, INFO.length() - 2));
                    } else if (q.codigo == 0x09) { resp(q, "02090" + modo + "020a00");
                    } else if (q.codigo == 0x08) {
                        resp(q, ""); if (!tipo.equals("teimoso") && !tipo.equals("soConfig")) modo = q.dados[2];
                        manda(new Quadro(0xC7, 0x0E, 0, seqF++, h("02040" + modo)).bytes());
                    } else if (q.codigo == 0xF3) {
                        int c = q.dados[1];
                        if (c == 0x0B) resp(q, "04000b0" + modo + "0" + forca);
                        else if (c == 0x07) resp(q, "030007" + String.format("%02x", som));
                    } else if (q.codigo == 0xF2) {
                        if (q.dados[2] == 7) som = q.dados[3] & 0xFF;
                        if (q.dados[2] == 0x0B && !tipo.equals("teimoso")) { modo = q.dados[3]; forca = q.dados[4]; }
                        resp(q, "");
                    }
                }
            }
        }
    }
    static final StringBuffer diario = new StringBuffer();
    static int quedas;
    static final Fone.Ouvinte OUV = new Fone.Ouvinte() {
        public void mudou(Fone f) { }
        public void caiu(Fone f, String m) { quedas++; }
        public void linha(String t) { diario.append(t).append('\n'); }
    };

    public static void main(String[] a) throws Exception {
        for (String s : REAIS) ok(Quadro.hex(um(s).bytes()).equals(s), "ida e volta do quadro real " + s.substring(6, 20));
        ok(Quadro.hex(Autenticacao.resposta(new byte[16])).equals("bca5905bc849392e7bf9fdcdc570ef77"), "resposta ao desafio do fone real");
        ok(Quadro.hex(Autenticacao.resposta(h("67c6697351ff4aec29cdbaabf2fbe346"))).equals("12953ffa34f0b875cd3b6850b974856c"), "resposta do fone real ao desafio");

        Estado e = new Estado();
        e.info(um(INFO).dados);
        ok(e.nome.equals("REDMI Buds 8") && e.versao.equals("5.2.0.2"), "nome e versao do fone real");
        ok(e.esq == 94 && e.dir == 94 && e.estojo == 79 && e.esqCarga && e.dirCarga && !e.estojoCarga, "bateria do fone real");
        e.aviso(um("fedcbac70e00066804005f5effef").dados);
        ok(e.esq == 95 && e.dir == 94 && !e.esqCarga && e.estojo == 79, "aviso real sem estojo mantem a ultima leitura");
        e.config(um("fedcbac7f400067104000b0000ef").dados, true);
        ok(e.modo == 0, "aviso real de modo desligado");
        for (String s : new String[] {"", "05", "ff00", "0207"}) { e.info(h(s)); e.aviso(h(s)); e.config(h(s), true); }
        ok(true, "dados cortados nao quebram");

        byte[] junto = h("00fefedc" + INFO + "fedcbac70e00066804005f5effef");
        for (int c = 1; c < junto.length; c++) {
            Quadro.Leitor l = new Quadro.Leitor();
            int n = l.recebe(Arrays.copyOf(junto, c), c).size() + l.recebe(Arrays.copyOfRange(junto, c, junto.length), junto.length - c).size();
            if (n != 2) throw new AssertionError("corte em " + c);
        }
        ok(true, "quadros cortados em qualquer ponto, com lixo antes");

        Falso f = new Falso("normal"); Fone fone = new Fone(f, OUV);
        ok(fone.abre(7000), "conexao completa com o fone simulado");
        ok(fone.estado.esq == 94 && fone.estado.modo == 0 && fone.estado.som == 0x15, "leitura inicial");
        for (int m : new int[] {1, 2, 0, 1}) ok(fone.modo(m) && f.modo == m, "troca pro modo " + m);
        ok(f.visto.stream().anyMatch(s -> s.matches("fedcbac4080004..020401ef")), "comando de ruido igual ao gravado");
        ok(fone.forca(1, 2) && f.forca == 2, "forca do cancelamento");
        ok(fone.som(5) && f.som == 5, "som graves");
        ok(fone.apita(1) && fone.paraDeApitar(), "achar o fone");
        ok(f.visto.contains(f.visto.stream().filter(s -> s.contains("040009" + "0101")).findFirst().get()), "comando de achar o esquerdo");
        f.fecha(); Thread.sleep(200);
        ok(!fone.vivo() && quedas == 1, "queda percebida");
        ok(!fone.modo(2), "comando depois da queda falha sem travar");

        fone = new Fone(new Falso("teimoso"), OUV);
        ok(fone.abre(7000) && !fone.modo(1) && fone.estado.modo == 0, "fone que nao troca: nao finge que trocou");
        fone.fecha();
        fone = new Fone(new Falso("soConfig"), OUV);
        ok(fone.abre(7000) && fone.modo(1) && fone.modo(2) && fone.modo(0), "fone que so troca o modo pela configuracao");
        fone.fecha();
        fone = new Fone(new Falso("semAuth"), OUV);
        ok(fone.abre(3000) && fone.modo(2), "fone que dispensa autenticacao");
        fone.fecha();
        fone = new Fone(new Falso("mudo"), OUV);
        ok(!fone.abre(3000), "canal de outro servico e recusado");
        fone.fecha();
        ok(quedas == 1, "fechar por conta propria nao conta como queda");

        FastPair fp = new FastPair(); e = new Estado();
        byte[] q = h("030100032b677d" + "03030003" + "4bd0ff");
        ok(!fp.recebe(q, 9, e) && fp.recebe(Arrays.copyOfRange(q, 9, q.length), q.length - 9, e), "Fast Pair em pedacos");
        ok(e.esq == 75 && e.dir == 80 && e.dirCarga && e.estojo == -1, "bateria pelo Fast Pair");
        System.out.println(feitos + " verificacoes passaram");
        System.exit(0);
    }
}
