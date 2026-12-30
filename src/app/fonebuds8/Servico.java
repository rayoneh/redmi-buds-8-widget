// SPDX-License-Identifier: AGPL-3.0-or-later
// Parte do Widget Buds 8. Creditos e avisos no arquivo NOTICE; licenca completa em LICENSE.
package app.fonebuds8;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.ParcelUuid;
import app.fonebuds8.proto.Estado;
import app.fonebuds8.proto.FastPair;
import app.fonebuds8.proto.Fone;
import app.fonebuds8.proto.Quadro;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;

/** Dono da conversa com o fone. Tudo o que fala com ele passa pela mesma fila, um pedido por vez. */
public final class Servico extends Service implements Fone.Ouvinte {
    static final String ATUALIZA = "atualiza", CHEGOU = "chegou", MODO = "modo", FORCA = "forca", SOM = "som",
        APITA = "apita", PARA_APITO = "paraApito", DIAGNOSTICO = "diagnostico", SAI = "sai";
    private static final String AVISO = "fone";
    private static final String BATERIA_GERAL = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED";
    private static final String DO_FONE = "android.bluetooth.headset.action.VENDOR_SPECIFIC_HEADSET_EVENT";

    private HandlerThread linha;
    private Handler fila;
    private volatile Fone fone;
    private volatile CanalRfcomm sobraBateria;
    private int tentativas;

    static Intent pedido(Context c, String acao, int a, int b) {
        return new Intent(c, Servico.class).setAction(acao).putExtra("a", a).putExtra("b", b);
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onCreate() {
        super.onCreate();
        Diario.vigiaQuedas(this);
        Compat.criaCanal(this, AVISO, "Ligação com o fone");
        linha = new HandlerThread("fila-fone");
        linha.start();
        fila = new Handler(linha.getLooper());
        IntentFilter f = new IntentFilter(BluetoothDevice.ACTION_ACL_DISCONNECTED);
        f.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        f.addAction(BATERIA_GERAL);
        Compat.registra(this, ouvido, f);
        IntentFilter h = new IntentFilter(DO_FONE); // avisos extras que alguns fones mandam pelo canal de chamada
        for (int marca : new int[] {911, 76, 85, 224}) h.addCategory("android.bluetooth.headset.intent.category.companyid." + marca);
        Compat.registra(this, ouvido, h);
    }

    @Override public int onStartCommand(final Intent i, int flags, final int id) {
        try {
            startForeground(1, notificacao());
        } catch (RuntimeException e) { // sem permissao, ou o Android nao deixa agora
            Diario.linha("servico: " + Compat.causa(e));
            stopSelf();
            return START_NOT_STICKY;
        }
        final String acao = i == null || i.getAction() == null ? CHEGOU : i.getAction();
        final int a = i == null ? 0 : i.getIntExtra("a", 0), b = i == null ? 0 : i.getIntExtra("b", 0);
        if (acao.equals(MODO)) Guarda.alvo = a;
        if (acao.equals(DIAGNOSTICO)) Guarda.diagnosticando = true;
        if (!acao.equals(SAI)) Guarda.ocupado = true;
        Guarda.mostra(this);
        fila.removeCallbacks(sair);
        fila.postDelayed(new Runnable() {
            @Override public void run() { atende(acao, a, b); }
        }, acao.equals(CHEGOU) ? 3500 : 0); // o fone acabou de conectar: espera o audio assentar
        return Guarda.manter(this) ? START_STICKY : START_NOT_STICKY;
    }

    private void atende(String acao, int a, int b) {
        try {
            if (acao.equals(SAI)) {
                stopSelf();
                return;
            }
            Guarda.recado(this, "");
            tentativas = 0;
            if (acao.equals(DIAGNOSTICO)) {
                diagnostico();
            } else {
                boolean novo = fone == null || !fone.vivo();
                if (garante()) {
                    if (acao.equals(ATUALIZA) && !novo) {
                        if (!fone.atualiza()) Guarda.recado(this, "O fone não respondeu");
                    } else if (acao.equals(MODO)) {
                        if (!fone.modo(a)) Guarda.recado(this, "O fone não confirmou a troca");
                    } else if (acao.equals(FORCA)) {
                        if (!fone.forca(a, b)) Guarda.recado(this, "O fone não confirmou a intensidade");
                    } else if (acao.equals(SOM)) {
                        if (!fone.som(a)) Guarda.recado(this, "O fone não confirmou o som");
                    } else if (acao.equals(APITA)) {
                        if (!fone.apita(a)) Guarda.recado(this, "O fone não aceitou tocar o som");
                        fila.removeCallbacks(calar);
                        fila.postDelayed(calar, 20000);
                    } else if (acao.equals(PARA_APITO)) {
                        fila.removeCallbacks(calar);
                        fone.paraDeApitar();
                    }
                } else if (Guarda.ligacao != Guarda.NADA && !acao.equals(ATUALIZA) && !acao.equals(CHEGOU)) {
                    Guarda.recado(this, "Controle ocupado pelo sistema");
                }
            }
        } catch (RuntimeException e) {
            Diario.linha("erro: " + Compat.causa(e));
            Guarda.recado(this, "Algo falhou: veja o diagnóstico");
        } finally {
            if (acao.equals(DIAGNOSTICO)) Guarda.diagnosticando = false;
            Guarda.ocupado = false;
            Guarda.alvo = -1;
            Guarda.mostra(this);
            if (!acao.equals(SAI)) depois();
        }
    }

    private final Runnable calar = new Runnable() {
        @Override public void run() {
            Fone f = fone;
            if (f != null && f.vivo()) f.paraDeApitar();
        }
    };

    private final Runnable sair = new Runnable() {
        @Override public void run() { stopSelf(); }
    };

    /** Sem ligacao, ou com "manter" desligado, o servico nao fica aberto a toa. */
    private void depois() {
        if (Guarda.ligacao == Guarda.NADA) fila.postDelayed(sair, 1500);
        else if (!Guarda.manter(this)) fila.postDelayed(sair, 25000);
    }

    /** true quando da pra controlar o fone. Sem isso, tenta pelo menos a bateria. */
    private boolean garante() {
        if (fone != null && fone.vivo()) return true;
        BluetoothDevice d = alvo();
        if (d == null) return false;
        if (conecta(d)) return true;
        if (bateriaFastPair(d)) {
            Guarda.ligacao = Guarda.SO_BATERIA;
            return false;
        }
        int g = Compat.bateriaGeral(d);
        if (g >= 0) {
            Guarda.ligacao = Guarda.SO_GERAL;
            Guarda.geral(this, g);
        } else {
            Guarda.ligacao = Guarda.NADA;
            Guarda.recado(this, "O fone não abriu o controle");
        }
        return false;
    }

    private BluetoothDevice alvo() {
        BluetoothAdapter r = Aparelho.radio(this);
        BluetoothDevice d = null;
        String porque = null;
        if (r == null || !r.isEnabled()) porque = "Bluetooth desligado";
        else if ((d = Aparelho.fone(this)) == null) porque = "Nenhum Redmi Buds pareado";
        else if (Compat.conectado(d) == 0) porque = "Fone desconectado";
        if (porque == null) return d;
        solta();
        Guarda.recado(this, porque);
        return null;
    }

    /** Jeitos de abrir o controle, do mais provavel ao palpite. O ultimo que deu certo vai primeiro. */
    private boolean conecta(BluetoothDevice d) {
        solta();
        int certo = Guarda.p(this).getInt("jeito", -1);
        if (certo >= 0 && tenta(d, certo)) return true;
        for (int j = 0; j < 5; j++) {
            if (j != certo && tenta(d, j)) return true;
        }
        return false;
    }

    private boolean tenta(BluetoothDevice d, int jeito) {
        String nome = jeito == 4 ? "GATT AF00" : "RFCOMM " + CanalRfcomm.CONTROLE[Math.max(0, jeito - 1)].substring(0, 8)
            + "/" + CanalRfcomm.CONTROLE[Math.max(0, jeito - 1)].substring(24) + (jeito == 1 ? " seguro" : "");
        Diario.linha("== tentativa: " + nome);
        Fone f = null;
        try {
            Fone.Canal canal = jeito == 4 ? CanalGatt.abre(this, d)
                : CanalRfcomm.abre(d, CanalRfcomm.CONTROLE[Math.max(0, jeito - 1)], jeito == 1);
            Diario.linha("canal aberto");
            f = new Fone(canal, this);
            Guarda.herda(this, f.estado);
            fone = f;
            if (f.abre(7000)) {
                Diario.linha("== fone respondeu por " + nome);
                Guarda.ligacao = Guarda.COMPLETO;
                Guarda.p(this).edit().putInt("jeito", jeito).apply();
                Guarda.salva(this, f.estado);
                return true;
            }
            Diario.linha("canal abriu, mas nao respondeu como Redmi Buds");
        } catch (IOException e) {
            Diario.linha("nao abriu: " + e.getMessage());
        }
        fone = null;
        if (f != null) f.fecha();
        return false;
    }

    /** Canal do Fast Pair: so leitura de bateria. Fica aberto pra receber as proximas. */
    private boolean bateriaFastPair(BluetoothDevice d) {
        Diario.linha("== tentativa: bateria pelo Fast Pair");
        final CanalRfcomm k;
        final InputStream in;
        try {
            k = CanalRfcomm.abre(d, CanalRfcomm.FAST_PAIR, false);
            in = k.entrada();
        } catch (IOException e) {
            Diario.linha("nao abriu: " + e.getMessage());
            return false;
        }
        final Estado e = new Estado();
        Guarda.herda(this, e);
        final boolean[] veio = {false};
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                FastPair fp = new FastPair();
                byte[] b = new byte[512];
                try {
                    for (int n; (n = in.read(b)) >= 0; ) {
                        Diario.linha("fp< " + Quadro.hex(Arrays.copyOf(b, n)));
                        if (!fp.recebe(b, n, e)) continue;
                        Guarda.salva(Servico.this, e);
                        synchronized (veio) {
                            veio[0] = true;
                            veio.notifyAll();
                        }
                    }
                } catch (IOException x) {
                    Diario.linha("Fast Pair fechou: " + x.getMessage());
                }
            }
        }, "leitor-fastpair");
        t.setDaemon(true);
        t.start();
        synchronized (veio) {
            try {
                if (!veio[0]) veio.wait(4000);
            } catch (InterruptedException x) {
                Thread.currentThread().interrupt();
            }
            if (veio[0]) {
                sobraBateria = k;
                return true;
            }
        }
        Diario.linha("Fast Pair abriu, mas nao mandou bateria");
        k.fecha();
        return false;
    }

    private void solta() {
        Fone f = fone;
        fone = null;
        if (f != null) f.fecha();
        CanalRfcomm s = sobraBateria;
        sobraBateria = null;
        if (s != null) s.fecha();
        Guarda.ligacao = Guarda.NADA;
    }

    // ---- avisos do fone (chegam de outra linha) ----

    @Override public void mudou(Fone f) {
        if (f == fone && Guarda.ligacao == Guarda.COMPLETO) Guarda.salva(this, f.estado);
    }

    @Override public void caiu(final Fone f, String motivo) {
        fila.post(new Runnable() {
            @Override public void run() {
                if (f != fone) return;
                solta();
                Guarda.mostra(Servico.this);
                religaDepois();
            }
        });
    }

    @Override public void linha(String t) { Diario.linha(t); }

    private void religaDepois() {
        BluetoothDevice d = Aparelho.fone(this);
        if (Guarda.manter(this) && tentativas < 3 && d != null && Compat.conectado(d) != 0) {
            fila.postDelayed(religa, 5000L << (2 * tentativas++)); // 5 s, 20 s, 80 s
        } else {
            depois();
        }
    }

    private final Runnable religa = new Runnable() {
        @Override public void run() {
            if (fone != null) return;
            boolean ok = garante();
            Guarda.mostra(Servico.this);
            if (!ok && Guarda.ligacao == Guarda.NADA) religaDepois();
        }
    };

    private final BroadcastReceiver ouvido = new BroadcastReceiver() {
        @Override public void onReceive(final Context c, Intent i) {
            String a = i.getAction();
            final BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if (BluetoothAdapter.ACTION_STATE_CHANGED.equals(a)) {
                int st = i.getIntExtra(BluetoothAdapter.EXTRA_STATE, 0);
                if (st == BluetoothAdapter.STATE_TURNING_OFF || st == BluetoothAdapter.STATE_OFF) foiEmbora("Bluetooth desligado");
            } else if (!Aparelho.ehO(c, d)) {
                return;
            } else if (BluetoothDevice.ACTION_ACL_DISCONNECTED.equals(a)) {
                // O fone tem duas ligacoes; so conta quando a principal caiu mesmo.
                fila.postDelayed(new Runnable() {
                    @Override public void run() {
                        if (Compat.conectado(d) != 1) foiEmbora("Fone desconectado");
                    }
                }, 1500);
            } else if (BATERIA_GERAL.equals(a)) {
                int n = i.getIntExtra("android.bluetooth.device.extra.BATTERY_LEVEL", -1);
                Diario.linha("bateria geral do Android: " + n);
                if (Guarda.ligacao == Guarda.SO_GERAL && n >= 0) Guarda.geral(c, n);
            } else if (DO_FONE.equals(a)) {
                Bundle x = i.getExtras();
                Object v = x.get("android.bluetooth.headset.extra.VENDOR_SPECIFIC_HEADSET_EVENT_ARGS");
                Diario.linha("aviso pelo canal de chamada: "
                    + x.get("android.bluetooth.headset.extra.VENDOR_SPECIFIC_HEADSET_EVENT_CMD") + " "
                    + (v instanceof Object[] ? Arrays.toString((Object[]) v) : v));
            }
        }
    };

    private void foiEmbora(final String porque) {
        fila.post(new Runnable() {
            @Override public void run() {
                fila.removeCallbacks(religa);
                solta();
                Guarda.recado(Servico.this, porque);
                stopSelf();
            }
        });
    }

    // ---- diagnostico: um toque conta tudo o que o fone e o celular respondem ----

    private void diagnostico() {
        Diario.limpa();
        Diario.linha("Widget Buds 8 versao 1.1");
        Diario.linha(Build.MANUFACTURER + " " + Build.MODEL + ", Android " + Build.VERSION.RELEASE + " (" + Build.VERSION.SDK_INT
            + "), sistema " + Build.VERSION.INCREMENTAL);
        solta();
        BluetoothDevice d = alvo();
        if (d == null) {
            Diario.resultado("parou antes de comecar: " + Guarda.p(this).getString("recado", ""));
            return;
        }
        Diario.esconde(d.getAddress());
        Diario.linha("fone: " + Aparelho.nome(d) + ", conectado=" + Compat.conectado(d) + ", tipo=" + d.getType()
            + ", bateria geral=" + Compat.bateriaGeral(d));
        ParcelUuid[] u = d.getUuids();
        if (u != null) for (ParcelUuid x : u) Diario.linha("servico " + x);
        sistemaXiaomi();
        String queda = Guarda.p(this).getString("queda", "");
        if (!queda.isEmpty()) {
            Diario.linha("o app fechou sozinho antes: " + queda);
            Guarda.p(this).edit().remove("queda").apply();
        }

        boolean ok = garante();
        String modos = "nao testado";
        if (ok) {
            for (int c : Fone.TODAS) fone.leConfig(c);
            int antes = fone.estado.modo;
            StringBuilder m = new StringBuilder();
            for (int x : new int[] {Estado.CANCELA, Estado.AMBIENTE, Estado.DESLIGADO}) {
                Diario.linha("== trocar pro modo " + x);
                m.append(x == 1 ? "cancelar=" : x == 2 ? " ambiente=" : " desligado=").append(fone.modo(x) ? "ok" : "falhou");
            }
            if (antes > 0) fone.modo(antes);
            modos = m.toString();
            if (fone != null && fone.estado.esqCarga && fone.estado.dirCarga) modos += " (os dois lados carregando no estojo)";
        }
        String[] nomes = {"nenhum", "so bateria geral", "so bateria dos lados", "completo"};
        android.content.SharedPreferences p = Guarda.p(this);
        Diario.resultado("acesso=" + nomes[Guarda.ligacao] + "; bateria E/D/estojo=" + p.getInt("esq", -1) + "/"
            + p.getInt("dir", -1) + "/" + p.getInt("estojo", -1) + "; geral=" + Compat.bateriaGeral(d) + "; modos: " + modos);
        Diario.linha("FIM");
    }

    /** Lista so os nomes dos servicos que o app de Bluetooth da Xiaomi deixa a vista, sem abrir nenhum. */
    private void sistemaXiaomi() {
        try {
            PackageInfo i = getPackageManager().getPackageInfo("com.xiaomi.bluetooth", PackageManager.GET_SERVICES);
            Diario.linha("com.xiaomi.bluetooth " + i.versionName);
            if (i.services != null) {
                for (ServiceInfo s : i.services) {
                    if (s.exported) Diario.linha("  servico aberto " + s.name + (s.permission == null ? "" : " exige " + s.permission));
                }
            }
        } catch (PackageManager.NameNotFoundException e) {
            Diario.linha("com.xiaomi.bluetooth nao existe neste celular");
        }
    }

    private Notification notificacao() {
        int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        Notification.Builder b = new Notification.Builder(this).setSmallIcon(R.drawable.ic_fone)
            .setContentTitle("Ligado ao fone").setContentText("Mantém a bateria e os controles do widget em dia")
            .setOngoing(true).setShowWhen(false)
            .setContentIntent(PendingIntent.getActivity(this, 2, new Intent(this, Tela.class), f))
            .addAction(new Notification.Action.Builder(R.drawable.ic_desligado, "Parar",
                PendingIntent.getService(this, 3, pedido(this, SAI, 0, 0), f)).build());
        Compat.poeCanal(b, AVISO);
        return b.build();
    }

    @Override public void onDestroy() {
        unregisterReceiver(ouvido);
        fila.removeCallbacksAndMessages(null);
        solta();
        linha.quit();
        Guarda.ocupado = false;
        Guarda.diagnosticando = false;
        Guarda.alvo = -1;
        Guarda.mostra(this);
        super.onDestroy();
    }
}
