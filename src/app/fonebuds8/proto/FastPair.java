// SPDX-License-Identifier: AGPL-3.0-or-later
// Parte do Widget Buds 8. Creditos e avisos no arquivo NOTICE; licenca completa em LICENSE.
package app.fonebuds8.proto;

/**
 * Canal de avisos do Google Fast Pair: grupo | codigo | tamanho(2) | dados.
 * Nao controla nada; o grupo 3, codigo 3 traz a bateria (esquerdo, direito, estojo).
 */
public final class FastPair {
    private byte[] buf = new byte[0];

    /** Devolve true se chegou bateria. */
    public boolean recebe(byte[] novo, int n, Estado e) {
        byte[] j = java.util.Arrays.copyOf(buf, buf.length + n);
        System.arraycopy(novo, 0, j, buf.length, n);
        int p = 0;
        boolean achou = false;
        while (j.length - p >= 4) {
            int tam = (j[p + 2] & 0xFF) << 8 | (j[p + 3] & 0xFF);
            if (j.length - p < 4 + tam) break;
            if (j[p] == 3 && j[p + 1] == 3 && tam >= 2) {
                e.bateria(java.util.Arrays.copyOfRange(j, p + 4, p + 4 + tam), 0);
                achou = true;
            }
            p += 4 + tam;
        }
        buf = java.util.Arrays.copyOfRange(j, p, j.length);
        if (buf.length > 4096) buf = new byte[0];
        return achou;
    }
}
