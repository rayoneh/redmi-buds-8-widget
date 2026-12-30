// SPDX-License-Identifier: AGPL-3.0-or-later
// Parte do Widget Buds 8. Creditos e avisos no arquivo NOTICE; licenca completa em LICENSE.
package app.fonebuds8;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Build;
import java.lang.reflect.Constructor;

/** Chamadas mais novas que a biblioteca de compilacao (API 23), e as poucas escondidas do Android. */
final class Compat {
    static final String CONECTAR = "android.permission.BLUETOOTH_CONNECT";
    static final String AVISAR = "android.permission.POST_NOTIFICATIONS";

    private Compat() {}

    static boolean podeBluetooth(Context c) {
        return Build.VERSION.SDK_INT < 31 || c.checkSelfPermission(CONECTAR) == 0;
    }

    static boolean iniciaServico(Context c, Intent i) {
        try {
            Context.class.getMethod("startForegroundService", Intent.class).invoke(c, i);
            return true;
        } catch (Exception e) {
            Diario.linha("o Android nao deixou iniciar o servico: " + causa(e));
            return false;
        }
    }

    static PendingIntent toqueServico(Context c, int pedido, Intent i) {
        int f = PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE;
        try {
            return (PendingIntent) PendingIntent.class
                .getMethod("getForegroundService", Context.class, int.class, Intent.class, int.class).invoke(null, c, pedido, i, f);
        } catch (Exception e) {
            return PendingIntent.getService(c, pedido, i, f);
        }
    }

    static void criaCanal(Context c, String id, String nome) {
        try {
            Class<?> k = Class.forName("android.app.NotificationChannel");
            Constructor<?> novo = k.getConstructor(String.class, CharSequence.class, int.class);
            Object canal = novo.newInstance(id, nome, 1); // IMPORTANCE_MIN: sem som e recolhida
            k.getMethod("setShowBadge", boolean.class).invoke(canal, false);
            NotificationManager.class.getMethod("createNotificationChannel", k)
                .invoke(c.getSystemService(Context.NOTIFICATION_SERVICE), canal);
        } catch (Exception e) {
            Diario.linha("canal de notificacao: " + causa(e));
        }
    }

    static void poeCanal(Notification.Builder b, String id) {
        try {
            Notification.Builder.class.getMethod("setChannelId", String.class).invoke(b, id);
        } catch (Exception e) {
            Diario.linha("canal da notificacao: " + causa(e));
        }
    }

    static void registra(Context c, BroadcastReceiver r, IntentFilter f) {
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                Context.class.getMethod("registerReceiver", BroadcastReceiver.class, IntentFilter.class, int.class)
                    .invoke(c, r, f, 2); // RECEIVER_EXPORTED: os avisos vem do servico de Bluetooth do Android
            } else {
                c.registerReceiver(r, f);
            }
        } catch (Exception e) {
            Diario.linha("receptor: " + causa(e));
        }
    }

    static boolean pedeWidget(Context c) {
        try {
            Object m = c.getSystemService(Context.APPWIDGET_SERVICE);
            Class<?> k = m.getClass();
            if (!Boolean.TRUE.equals(k.getMethod("isRequestPinAppWidgetSupported").invoke(m))) return false;
            Object r = k.getMethod("requestPinAppWidget", ComponentName.class, android.os.Bundle.class, PendingIntent.class)
                .invoke(m, new ComponentName(c, Widget.class), null, null);
            return Boolean.TRUE.equals(r);
        } catch (Exception e) {
            return false;
        }
    }

    /** 1 ligado, 0 desligado, -1 o Android nao contou. */
    static int conectado(BluetoothDevice d) {
        try {
            return Boolean.TRUE.equals(BluetoothDevice.class.getMethod("isConnected").invoke(d)) ? 1 : 0;
        } catch (Exception e) {
            return -1;
        }
    }

    /** Bateria unica que o Android mostra pra qualquer fone; -1 sem leitura. */
    static int bateriaGeral(BluetoothDevice d) {
        try {
            int n = (Integer) BluetoothDevice.class.getMethod("getBatteryLevel").invoke(d);
            return n >= 0 && n <= 100 ? n : -1;
        } catch (Exception e) {
            return -1;
        }
    }

    static String causa(Throwable e) {
        Throwable t = e.getCause() != null ? e.getCause() : e;
        return t.getClass().getSimpleName() + (t.getMessage() == null ? "" : ": " + t.getMessage());
    }
}
