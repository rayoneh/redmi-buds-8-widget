// SPDX-License-Identifier: AGPL-3.0-or-later
// Parte do Widget Buds 8. Creditos e avisos no arquivo NOTICE; licenca completa em LICENSE.
package app.fonebuds8;

import android.bluetooth.BluetoothDevice;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Acorda quando o fone conecta no celular. */
public final class Receptor extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (!BluetoothDevice.ACTION_ACL_CONNECTED.equals(i.getAction())) return;
        if (!Compat.podeBluetooth(c) || !Guarda.manter(c)) return;
        BluetoothDevice d = i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
        if (Aparelho.ehO(c, d)) Compat.iniciaServico(c, Servico.pedido(c, Servico.CHEGOU, 0, 0));
    }
}
