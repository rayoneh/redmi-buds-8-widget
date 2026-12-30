// SPDX-License-Identifier: AGPL-3.0-or-later
// Parte do Widget Buds 8. Creditos e avisos no arquivo NOTICE; licenca completa em LICENSE.
package app.fonebuds8;

import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothGatt;
import android.bluetooth.BluetoothGattCallback;
import android.bluetooth.BluetoothGattCharacteristic;
import android.bluetooth.BluetoothGattDescriptor;
import android.bluetooth.BluetoothGattService;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import app.fonebuds8.proto.Fone;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * Plano B: o mesmo protocolo por Bluetooth de baixa energia, que mais de um app pode usar ao mesmo tempo.
 * Servico AF00 e um palpite tirado do projeto xearbudsd; nao confirmado no Redmi Buds 8.
 */
final class CanalGatt extends BluetoothGattCallback implements Fone.Canal {
    private static final UUID CCCD = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb");
    private static final byte[] FIM = new byte[0];

    private final LinkedBlockingQueue<byte[]> chegou = new LinkedBlockingQueue<byte[]>();
    private final Semaphore passo = new Semaphore(0);
    private volatile boolean aberto = true, certo;
    private volatile int mtu = 23;
    private BluetoothGatt g;
    private BluetoothGattCharacteristic escreve;

    static CanalGatt abre(Context c, BluetoothDevice d) throws IOException {
        CanalGatt k = new CanalGatt();
        k.g = d.connectGatt(c, false, k, BluetoothDevice.TRANSPORT_LE);
        if (k.g == null) throw new IOException("sem baixa energia");
        try {
            k.espera(8000, "conectar");
            if (k.g.requestMtu(247)) k.passo.tryAcquire(3, TimeUnit.SECONDS);
            k.passo.drainPermits();
            if (!k.g.discoverServices()) throw new IOException("servicos");
            k.espera(6000, "servicos");
            BluetoothGattCharacteristic le = null;
            for (BluetoothGattService s : k.g.getServices()) {
                StringBuilder b = new StringBuilder("GATT ").append(curto(s.getUuid())).append(':');
                for (BluetoothGattCharacteristic ch : s.getCharacteristics()) {
                    String u = curto(ch.getUuid());
                    b.append(' ').append(u).append('/').append(Integer.toHexString(ch.getProperties()));
                    if (!"af00".equals(curto(s.getUuid()))) continue;
                    if (k.escreve == null && ("af05".equals(u) || "af07".equals(u))) k.escreve = ch;
                    if (le == null && ("af06".equals(u) || "af08".equals(u))) le = ch;
                }
                Diario.linha(b.toString());
            }
            if (k.escreve == null || le == null) throw new IOException("sem o servico AF00");
            k.g.setCharacteristicNotification(le, true);
            BluetoothGattDescriptor dsc = le.getDescriptor(CCCD);
            if (dsc != null) {
                dsc.setValue(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE);
                if (k.g.writeDescriptor(dsc)) k.espera(3000, "ligar avisos");
            }
            return k;
        } catch (InterruptedException e) {
            k.fecha();
            Thread.currentThread().interrupt();
            throw new IOException("interrompido");
        } catch (IOException e) {
            k.fecha();
            throw e;
        }
    }

    private static String curto(UUID u) {
        String s = u.toString();
        return s.endsWith("-0000-1000-8000-00805f9b34fb") ? s.substring(4, 8) : s;
    }

    private void espera(long ms, String oque) throws IOException, InterruptedException {
        if (!passo.tryAcquire(ms, TimeUnit.MILLISECONDS)) throw new IOException("demorou: " + oque);
        if (!certo) throw new IOException("falhou: " + oque);
    }

    private void anda(boolean ok) {
        certo = ok;
        passo.release();
    }

    @Override public void onConnectionStateChange(BluetoothGatt q, int st, int novo) {
        if (novo == BluetoothProfile.STATE_CONNECTED) {
            anda(st == 0);
        } else if (novo == BluetoothProfile.STATE_DISCONNECTED) {
            Diario.linha("GATT desconectou, codigo " + st);
            aberto = false;
            chegou.add(FIM);
            anda(false);
        }
    }

    @Override public void onMtuChanged(BluetoothGatt q, int m, int st) {
        if (st == 0) mtu = m;
        anda(true);
    }

    @Override public void onServicesDiscovered(BluetoothGatt q, int st) { anda(st == 0); }
    @Override public void onDescriptorWrite(BluetoothGatt q, BluetoothGattDescriptor d, int st) { anda(st == 0); }
    @Override public void onCharacteristicWrite(BluetoothGatt q, BluetoothGattCharacteristic c, int st) { anda(st == 0); }

    @Override public void onCharacteristicChanged(BluetoothGatt q, BluetoothGattCharacteristic c) {
        byte[] v = c.getValue();
        if (v != null && v.length > 0) chegou.add(v.clone());
    }

    @Override public InputStream entrada() {
        return new InputStream() {
            private byte[] sobra = FIM;
            private int p;

            @Override public int read() throws IOException {
                byte[] um = new byte[1];
                return read(um, 0, 1) < 0 ? -1 : um[0] & 0xFF;
            }

            @Override public int read(byte[] b, int o, int n) throws IOException {
                if (p >= sobra.length) {
                    if (!aberto && chegou.isEmpty()) return -1;
                    try {
                        sobra = chegou.take();
                    } catch (InterruptedException e) {
                        Thread.currentThread().interrupt();
                        return -1;
                    }
                    p = 0;
                    if (sobra.length == 0) return -1;
                }
                int k = Math.min(n, sobra.length - p);
                System.arraycopy(sobra, p, b, o, k);
                p += k;
                return k;
            }
        };
    }

    @Override public OutputStream saida() {
        return new OutputStream() {
            @Override public void write(int b) throws IOException { write(new byte[] {(byte) b}, 0, 1); }

            @Override public void write(byte[] b, int o, int n) throws IOException {
                try {
                    for (int i = 0; i < n; ) {
                        if (!aberto) throw new IOException("GATT fechado");
                        int k = Math.min(mtu - 3, n - i);
                        byte[] parte = new byte[k];
                        System.arraycopy(b, o + i, parte, 0, k);
                        escreve.setValue(parte);
                        passo.drainPermits();
                        if (!g.writeCharacteristic(escreve)) throw new IOException("GATT recusou");
                        espera(3000, "escrever");
                        i += k;
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    throw new IOException("interrompido");
                }
            }
        };
    }

    @Override public void fecha() {
        aberto = false;
        chegou.add(FIM);
        BluetoothGatt q = g;
        if (q != null) {
            q.disconnect();
            q.close();
        }
    }
}
