// SPDX-License-Identifier: AGPL-3.0-or-later
// Portado para Java em 2026-12-30 de redmi-buds-bar (ChristianVeneko), que portou do Gadgetbridge
// (Copyright (C) 2024 Jonathan Gobbo e colaboradores do Gadgetbridge). Veja o arquivo NOTICE.
package app.fonebuds8.proto;

/** O que o fone contou por ultimo. -1 quer dizer que nao se sabe. */
public final class Estado {
    public static final int DESLIGADO = 0, CANCELA = 1, AMBIENTE = 2;

    public int esq = -1, dir = -1, estojo = -1;
    public boolean esqCarga, dirCarga, estojoCarga;
    public int modo = -1, forcaCancela = -1, forcaAmbiente = -1, som = -1;
    public String nome = "", versao = "";

    /** Bit 7 = carregando, bits 0 a 6 = porcentagem; FF (ou 7F) = sem leitura. */
    static int nivel(byte b) {
        int v = b & 0x7F;
        return v > 100 ? -1 : v;
    }

    static boolean carga(byte b) { return nivel(b) >= 0 && (b & 0x80) != 0; }

    /** A leitura do estojo some quando ele esta fechado longe do fone: mantem a ultima conhecida. */
    public void bateria(byte[] d, int i) {
        if (d.length < i + 2) return;
        esq = nivel(d[i]);
        esqCarga = carga(d[i]);
        dir = nivel(d[i + 1]);
        dirCarga = carga(d[i + 1]);
        if (d.length > i + 2) {
            if (nivel(d[i + 2]) >= 0) estojo = nivel(d[i + 2]);
            estojoCarga = carga(d[i + 2]);
        }
    }

    interface Item { void item(int id, byte[] d, int ini, int fim); }

    /** Listas "tamanho | id | dados", em que o tamanho conta o id. */
    static void lista(byte[] d, Item cb) {
        int i = 0;
        while (i + 1 < d.length) {
            int n = d[i] & 0xFF;
            if (n < 1 || i + 1 + n > d.length) break;
            cb.item(d[i + 1] & 0xFF, d, i + 2, i + 1 + n);
            i += n + 1;
        }
    }

    public void info(byte[] dados) {
        lista(dados, new Item() {
            @Override public void item(int id, byte[] d, int a, int b) {
                if (id == 0x00) {
                    nome = new String(d, a, b - a, java.nio.charset.StandardCharsets.UTF_8);
                } else if (id == 0x01 && b - a >= 2) {
                    versao = ((d[a] >> 4) & 15) + "." + (d[a] & 15) + "." + ((d[a + 1] >> 4) & 15) + "." + (d[a + 1] & 15);
                } else if (id == 0x07) {
                    bateria(java.util.Arrays.copyOfRange(d, a, b), 0);
                }
            }
        });
    }

    public void situacao(byte[] dados) {
        lista(dados, new Item() {
            @Override public void item(int id, byte[] d, int a, int b) {
                if (id == 0x09 && b > a) modo(d[a]);
            }
        });
    }

    public void aviso(byte[] dados) {
        lista(dados, new Item() {
            @Override public void item(int id, byte[] d, int a, int b) {
                if (id == 0x00 && b - a >= 3) bateria(java.util.Arrays.copyOfRange(d, a, b), 0);
                else if (id == 0x04 && b > a) modo(d[a]);
            }
        });
    }

    public void config(byte[] dados, final boolean aviso) {
        lista(dados, new Item() {
            @Override public void item(int zero, byte[] d, int a, int b) {
                if (b <= a) return;
                int id = d[a] & 0xFF;
                if (id == 0x07 && b - a >= 2) {
                    som = d[a + 1] & 0xFF;
                } else if (id == 0x0B && b - a >= 3) {
                    int m = d[a + 1] & 0xFF, f = d[a + 2] & 0xFF;
                    if (aviso) modo(d[a + 1]);
                    if (m == CANCELA) forcaCancela = f;
                    if (m == AMBIENTE) forcaAmbiente = f;
                }
            }
        });
    }

    private void modo(byte b) {
        if (b >= 0 && b <= 2) modo = b;
    }
}
