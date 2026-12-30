// SPDX-License-Identifier: AGPL-3.0-or-later
// Portado para Java em 2026-12-30 de redmi-buds-bar (ChristianVeneko), que portou do Gadgetbridge
// (Copyright (C) 2024 Jonathan Gobbo e colaboradores do Gadgetbridge). Veja o arquivo NOTICE.
package app.fonebuds8.proto;

import java.security.SecureRandom;

/** Desafio e resposta que o fone exige antes de aceitar comandos (variante do SAFER+). */
public final class Autenticacao {
    private static final int PADRAO = 0x9999;
    private static final int[] SEQUENCIA = {
        0x11, 0x22, 0x33, 0x33, 0x22, 0x11, 0x11, 0x22, 0x33, 0x33, 0x22, 0x11, 0x11, 0x22, 0x33, 0x33};
    private static final int[][] COEF = {
        {2, 1, 1, 1, 4, 2, 1, 1, 2, 2, 4, 2, 4, 4, 16, 8},
        {2, 1, 1, 1, 4, 2, 1, 1, 1, 1, 2, 1, 2, 2, 8, 4},
        {1, 1, 4, 2, 2, 2, 4, 2, 16, 8, 4, 4, 2, 1, 1, 1},
        {1, 1, 4, 2, 1, 1, 2, 1, 8, 4, 2, 2, 2, 1, 1, 1},
        {16, 8, 2, 2, 4, 2, 4, 4, 1, 1, 4, 2, 1, 1, 2, 1},
        {8, 4, 1, 1, 2, 1, 2, 2, 1, 1, 4, 2, 1, 1, 2, 1},
        {2, 2, 4, 2, 4, 4, 16, 8, 2, 1, 1, 1, 4, 2, 1, 1},
        {1, 1, 2, 1, 2, 2, 8, 4, 2, 1, 1, 1, 4, 2, 1, 1},
        {4, 2, 4, 4, 16, 8, 2, 2, 1, 1, 2, 1, 1, 1, 4, 2},
        {2, 1, 2, 2, 8, 4, 1, 1, 1, 1, 2, 1, 1, 1, 4, 2},
        {4, 4, 16, 8, 1, 1, 2, 1, 4, 2, 1, 1, 4, 2, 2, 2},
        {2, 2, 8, 4, 1, 1, 2, 1, 4, 2, 1, 1, 2, 1, 1, 1},
        {1, 1, 2, 1, 1, 1, 4, 2, 4, 4, 16, 8, 2, 2, 4, 2},
        {1, 1, 2, 1, 1, 1, 4, 2, 2, 2, 8, 4, 1, 1, 2, 1},
        {4, 2, 1, 1, 2, 1, 1, 1, 4, 2, 2, 2, 16, 8, 4, 4},
        {4, 2, 1, 1, 2, 1, 1, 1, 2, 1, 1, 1, 8, 4, 2, 2}};

    private static final int[][] VIES = new int[16][16];
    private static final int[] EXP = new int[256];
    private static final int[] LOG = new int[256];

    static {
        for (int i = 0; i < 16; i++) {
            for (int j = 0; j < 16; j++) {
                int v = potencia(45, potencia(45, 17 * (i + 2) + (j + 1), 257), 257);
                VIES[i][j] = v == 256 ? 0 : v;
            }
        }
        for (int i = 0; i < 256; i++) {
            int v = potencia(45, i, 257);
            EXP[i] = i == 128 ? 0 : v & 0xFF;
            if (i > 0 && v != 256) LOG[v] = i;
        }
        LOG[0] = 128;
    }

    private Autenticacao() {}

    private static int potencia(int base, int expoente, int modulo) {
        long r = 1, b = base % modulo;
        for (int e = expoente; e > 0; e >>= 1) {
            if ((e & 1) == 1) r = r * b % modulo;
            b = b * b % modulo;
        }
        return (int) r;
    }

    private static boolean xor(int i) { return ((1 << i) & PADRAO) != 0; }

    private static int[][] chaves(byte[] desafio) {
        int[][] chaves = new int[17][16];
        int[] reg = new int[17];
        for (int i = 0; i < 16; i++) reg[i] = desafio[i] & 0xFF;
        reg[15] ^= 6;
        for (int i = 0; i < 16; i++) {
            chaves[0][i] = reg[i];
            reg[16] ^= reg[i];
        }
        for (int k = 1; k <= 16; k++) {
            for (int i = 0; i < 17; i++) reg[i] = ((reg[i] >> 5) | (reg[i] << 3)) & 0xFF;
            for (int i = 0; i < 16; i++) chaves[k][i] = (reg[(k + i) % 17] + VIES[k - 1][i]) & 0xFF;
        }
        return chaves;
    }

    public static byte[] resposta(byte[] desafio) {
        if (desafio.length != 16) throw new IllegalArgumentException("desafio precisa de 16 bytes");
        int[][] k = chaves(desafio);
        int[] c = SEQUENCIA.clone();
        for (int r = 0; r < 8; r++) {
            if (r == 2) {
                for (int i = 0; i < 16; i++) {
                    c[i] = xor(i) ? c[i] ^ SEQUENCIA[i] : (c[i] + SEQUENCIA[i]) & 0xFF;
                }
            }
            for (int i = 0; i < 16; i++) {
                c[i] = xor(i) ? c[i] ^ k[r * 2][i] : (c[i] + k[r * 2][i]) & 0xFF;
                c[i] = xor(i) ? EXP[c[i]] : LOG[c[i]];
                c[i] = xor(i) ? (k[r * 2 + 1][i] + c[i]) & 0xFF : k[r * 2 + 1][i] ^ c[i];
            }
            int[] copia = c.clone();
            for (int i = 0; i < 16; i++) {
                int soma = 0;
                for (int j = 0; j < 16; j++) soma += COEF[i][j] * copia[j];
                c[i] = soma & 0xFF;
            }
        }
        byte[] saida = new byte[16];
        for (int i = 0; i < 16; i++) {
            saida[i] = (byte) (xor(i) ? k[16][i] ^ c[i] : c[i] + k[16][i]);
        }
        return saida;
    }

    public static byte[] desafio() {
        byte[] d = new byte[16];
        new SecureRandom().nextBytes(d);
        return d;
    }
}
