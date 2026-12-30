// SPDX-License-Identifier: AGPL-3.0-or-later
// Parte do Widget Buds 8. Creditos e avisos no arquivo NOTICE; licenca completa em LICENSE.
package app.fonebuds8;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.bluetooth.BluetoothDevice;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.widget.RemoteViews;

/** O widget da tela inicial. So desenha o que esta na Guarda. */
public final class Widget extends AppWidgetProvider {
    @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { desenha(c); }

    @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { desenha(c); }

    static void desenha(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        if (m == null) return;
        for (int id : m.getAppWidgetIds(new ComponentName(c, Widget.class))) {
            int alt = m.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 200);
            m.updateAppWidget(id, monta(c, alt == 0 || alt >= 134));
        }
    }

    private static RemoteViews monta(Context c, boolean comModos) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget);
        SharedPreferences p = Guarda.p(c);
        boolean pode = Compat.podeBluetooth(c);

        String nome = c.getString(R.string.fone);
        if (pode) {
            BluetoothDevice d = Aparelho.fone(c);
            if (d != null) nome = Aparelho.nome(d);
        }
        v.setTextViewText(R.id.nome, nome);
        v.setTextViewText(R.id.situacao, pode ? Guarda.situacao(c) : "Toque pra dar a permissão");

        int geral = p.getInt("geral", -1);
        if (geral >= 0) {
            bateria(v, R.id.b1_rotulo, R.id.b1_valor, R.id.b1_barra, R.id.b1_raio, "Fone", geral, false);
            v.setViewVisibility(R.id.b2, View.GONE);
            v.setViewVisibility(R.id.b3, View.GONE);
        } else {
            bateria(v, R.id.b1_rotulo, R.id.b1_valor, R.id.b1_barra, R.id.b1_raio, "Esq.", p.getInt("esq", -1), p.getBoolean("esqC", false));
            bateria(v, R.id.b2_rotulo, R.id.b2_valor, R.id.b2_barra, R.id.b2_raio, "Dir.", p.getInt("dir", -1), p.getBoolean("dirC", false));
            bateria(v, R.id.b3_rotulo, R.id.b3_valor, R.id.b3_barra, R.id.b3_raio, "Estojo", p.getInt("estojo", -1), p.getBoolean("estojoC", false));
            v.setViewVisibility(R.id.b2, View.VISIBLE);
            v.setViewVisibility(R.id.b3, View.VISIBLE);
        }

        v.setViewVisibility(R.id.modos, comModos ? View.VISIBLE : View.GONE);
        int modo = Guarda.alvo >= 0 ? Guarda.alvo : Guarda.ligacao == Guarda.COMPLETO ? p.getInt("modo", -1) : -1;
        int[] botoes = {R.id.m0, R.id.m1, R.id.m2};
        for (int i = 0; i < 3; i++) {
            v.setInt(botoes[i], "setBackgroundResource", i == modo ? R.drawable.pilula_ativa : R.drawable.pilula);
        }

        PendingIntent abre = PendingIntent.getActivity(c, 1, new Intent(c, Tela.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        v.setOnClickPendingIntent(R.id.topo, abre);
        v.setOnClickPendingIntent(R.id.baterias, pode ? Compat.toqueServico(c, 10, Servico.pedido(c, Servico.ATUALIZA, 0, 0)) : abre);
        for (int i = 0; i < 3; i++) {
            v.setOnClickPendingIntent(botoes[i], pode ? Compat.toqueServico(c, 20 + i, Servico.pedido(c, Servico.MODO, i, 0)) : abre);
        }
        v.setOnClickPendingIntent(R.id.anterior, tecla(c, KeyEvent.KEYCODE_MEDIA_PREVIOUS));
        v.setOnClickPendingIntent(R.id.toca, tecla(c, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE));
        v.setOnClickPendingIntent(R.id.proxima, tecla(c, KeyEvent.KEYCODE_MEDIA_NEXT));
        return v;
    }

    private static PendingIntent tecla(Context c, int k) {
        return PendingIntent.getBroadcast(c, 100 + k, new Intent(c, Teclas.class).putExtra("tecla", k),
            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void bateria(RemoteViews v, int rotulo, int valor, int barra, int raio, String nome, int n, boolean carga) {
        v.setTextViewText(rotulo, nome);
        v.setTextViewText(valor, n < 0 ? "--" : n + "%");
        v.setProgressBar(barra, 100, Math.max(0, n), false);
        v.setViewVisibility(raio, carga ? View.VISIBLE : View.GONE);
    }
}
