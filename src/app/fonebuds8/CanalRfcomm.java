// SPDX-License-Identifier: AGPL-3.0-or-later
// Parte do Widget Buds 8. Creditos e avisos no arquivo NOTICE; licenca completa em LICENSE.
package app.fonebuds8;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import app.fonebuds8.proto.Fone;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;

/** Canal Bluetooth comum (RFCOMM). */
final class CanalRfcomm implements Fone.Canal {
    /** Canal de controle da Xiaomi, na ordem em que o app oficial tenta. */
    static final String[] CONTROLE = {
        "0000fd2d-0000-1000-8000-00805f9b34fb",
        "00001101-0000-1000-8000-008584d01810",
        "00001101-0000-1000-8000-00805f9b34fb"};
    static final String FAST_PAIR = "df21fe2c-2515-4fdb-8886-f12c4d67927c";

    private final BluetoothSocket s;

    private CanalRfcomm(BluetoothSocket s) { this.s = s; }

    static CanalRfcomm abre(BluetoothDevice d, String uuid, boolean seguro) throws IOException {
        final UUID u = UUID.fromString(uuid);
        final BluetoothSocket s = seguro ? d.createRfcommSocketToServiceRecord(u) : d.createInsecureRfcommSocketToServiceRecord(u);
        final boolean[] fim = {false};
        Thread vigia = new Thread(new Runnable() { // connect() pode ficar preso muito tempo
            @Override public void run() {
                synchronized (fim) {
                    try {
                        if (!fim[0]) fim.wait(9000);
                    } catch (InterruptedException e) {
                        return;
                    }
                    if (!fim[0]) solta(s);
                }
            }
        }, "vigia-rfcomm");
        vigia.setDaemon(true);
        vigia.start();
        try {
            s.connect();
            return new CanalRfcomm(s);
        } catch (IOException e) {
            solta(s);
            throw e;
        } finally {
            synchronized (fim) {
                fim[0] = true;
                fim.notifyAll();
            }
        }
    }

    private static void solta(BluetoothSocket s) {
        try {
            s.close();
        } catch (IOException e) {
            Diario.linha("ao fechar: " + e.getMessage());
        }
    }

    @Override public InputStream entrada() throws IOException { return s.getInputStream(); }
    @Override public OutputStream saida() throws IOException { return s.getOutputStream(); }
    @Override public void fecha() { solta(s); }
}
