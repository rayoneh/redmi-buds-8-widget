// SPDX-License-Identifier: AGPL-3.0-or-later
// Parte do Widget Buds 8. Creditos e avisos no arquivo NOTICE; licenca completa em LICENSE.
package app.fonebuds8;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.Context;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Acha o fone entre os aparelhos ja pareados. */
final class Aparelho {
    private Aparelho() {}

    static BluetoothAdapter radio(Context c) {
        BluetoothManager m = (BluetoothManager) c.getSystemService(Context.BLUETOOTH_SERVICE);
        return m == null ? null : m.getAdapter();
    }

    static String nome(BluetoothDevice d) {
        String n = d.getName();
        return n == null || n.isEmpty() ? "Sem nome" : n;
    }

    static boolean parece(BluetoothDevice d) {
        String n = nome(d).toLowerCase(Locale.ROOT);
        return n.contains("redmi buds") || n.contains("xiaomi buds") || n.contains("poco buds");
    }

    static List<BluetoothDevice> pareados(Context c) {
        List<BluetoothDevice> l = new ArrayList<BluetoothDevice>();
        BluetoothAdapter r = radio(c);
        if (r != null && Compat.podeBluetooth(c) && r.getBondedDevices() != null) l.addAll(r.getBondedDevices());
        return l;
    }

    /** O escolhido na tela; senao o Buds conectado; senao o primeiro Buds pareado. */
    static BluetoothDevice fone(Context c) {
        String fixo = Guarda.p(c).getString("endereco", "");
        BluetoothDevice melhor = null;
        for (BluetoothDevice d : pareados(c)) {
            if (d.getAddress().equals(fixo)) return d;
            if (!parece(d)) continue;
            if (melhor == null || (Compat.conectado(melhor) != 1 && Compat.conectado(d) == 1)) melhor = d;
        }
        return melhor;
    }

    static boolean ehO(Context c, BluetoothDevice d) {
        BluetoothDevice f = d == null ? null : fone(c);
        return f != null && f.getAddress().equals(d.getAddress());
    }
}
