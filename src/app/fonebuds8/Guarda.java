// SPDX-License-Identifier: AGPL-3.0-or-later
// Parte do Widget Buds 8. Creditos e avisos no arquivo NOTICE; licenca completa em LICENSE.
package app.fonebuds8;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import app.fonebuds8.proto.Estado;

/** O que o widget e a tela mostram. Fica salvo pra sobreviver quando o Android fecha o app. */
final class Guarda {
    /** Como estamos falando com o fone. */
    static final int NADA = 0, SO_GERAL = 1, SO_BATERIA = 2, COMPLETO = 3;

    /** Valem so enquanto o app esta vivo. */
    static volatile int ligacao = NADA;
    static volatile boolean ocupado;
    static volatile int alvo = -1;
    static volatile boolean diagnosticando;
    static Runnable tela;

    private Guarda() {}

    static SharedPreferences p(Context c) { return c.getSharedPreferences("estado", Context.MODE_PRIVATE); }

    static void salva(Context c, Estado e) {
        p(c).edit().putInt("esq", e.esq).putInt("dir", e.dir).putInt("estojo", e.estojo)
            .putBoolean("esqC", e.esqCarga).putBoolean("dirC", e.dirCarga).putBoolean("estojoC", e.estojoCarga)
            .putInt("modo", e.modo).putInt("fc", e.forcaCancela).putInt("fa", e.forcaAmbiente).putInt("som", e.som)
            .putString("versao", e.versao).putInt("geral", -1).apply();
        mostra(c);
    }

    /** Leituras antigas do estojo continuam valendo quando o fone reconecta. */
    static void herda(Context c, Estado e) { e.estojo = p(c).getInt("estojo", -1); }

    static void geral(Context c, int n) {
        p(c).edit().putInt("geral", n).putInt("modo", -1).apply();
        mostra(c);
    }

    static void recado(Context c, String s) {
        p(c).edit().putString("recado", s).apply();
        if (!s.isEmpty()) Diario.linha("recado: " + s);
        mostra(c);
    }

    static String situacao(Context c) {
        if (diagnosticando) return "Fazendo o diagnóstico…";
        if (ocupado && ligacao == NADA) return "Conectando…";
        String r = p(c).getString("recado", "");
        if (!r.isEmpty()) return r;
        if (ligacao == COMPLETO) return "Conectado";
        if (ligacao == SO_BATERIA) return "Só bateria";
        if (ligacao == SO_GERAL) return "Só bateria geral";
        return "Toque na bateria pra atualizar";
    }

    static boolean manter(Context c) { return p(c).getBoolean("manter", true); }

    static void mostra(final Context c) {
        Widget.desenha(c);
        new Handler(Looper.getMainLooper()).post(new Runnable() {
            @Override public void run() { if (tela != null) tela.run(); }
        });
    }
}
