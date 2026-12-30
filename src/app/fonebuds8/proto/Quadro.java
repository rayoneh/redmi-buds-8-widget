// SPDX-License-Identifier: AGPL-3.0-or-later
// Portado para Java em 2026-12-30 de redmi-buds-bar (ChristianVeneko), que portou do Gadgetbridge
// (Copyright (C) 2024 Jonathan Gobbo e colaboradores do Gadgetbridge). Veja o arquivo NOTICE.
package app.fonebuds8.proto;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Uma mensagem do fone: FE DC BA | tipo | codigo | tamanho(2) | [status] | sequencia | dados | EF. */
public final class Quadro {
    public static final int PEDIDO = 0xC4, RESPOSTA = 0x04, PEDIDO_FONE = 0xC0, AVISO_FONE = 0xC7;
    public static final int INFO = 0x02, RUIDO = 0x08, SITUACAO = 0x09, AVISO = 0x0E,
        DESAFIO = 0x50, CONFIRMA = 0x51, GRAVA = 0xF2, LE = 0xF3, AVISO_CONFIG = 0xF4;

    public final int tipo, codigo, status, seq;
    public final byte[] dados;

    public Quadro(int tipo, int codigo, int status, int seq, byte[] dados) {
        this.tipo = tipo;
        this.codigo = codigo;
        this.status = status;
        this.seq = seq & 0xFF;
        this.dados = dados;
    }

    /** Pedidos e avisos nao levam o byte de status. */
    public boolean ehPedido() { return (tipo & 0x40) != 0; }

    public byte[] bytes() {
        int extra = ehPedido() ? 1 : 2;
        int n = dados.length + extra;
        byte[] b = new byte[7 + n + 1];
        b[0] = (byte) 0xFE;
        b[1] = (byte) 0xDC;
        b[2] = (byte) 0xBA;
        b[3] = (byte) tipo;
        b[4] = (byte) codigo;
        b[5] = (byte) (n >> 8);
        b[6] = (byte) n;
        int i = 7;
        if (extra == 2) b[i++] = (byte) status;
        b[i++] = (byte) seq;
        System.arraycopy(dados, 0, b, i, dados.length);
        b[b.length - 1] = (byte) 0xEF;
        return b;
    }

    public static String hex(byte[] b) {
        StringBuilder s = new StringBuilder(b.length * 2);
        for (byte x : b) s.append(Character.forDigit((x >> 4) & 15, 16)).append(Character.forDigit(x & 15, 16));
        return s.toString();
    }

    /** Junta pedacos ate formar quadros inteiros; pula lixo. */
    public static final class Leitor {
        private byte[] buf = new byte[0];

        public List<Quadro> recebe(byte[] novo, int n) {
            byte[] j = Arrays.copyOf(buf, buf.length + n);
            System.arraycopy(novo, 0, j, buf.length, n);
            buf = j;
            List<Quadro> saida = new ArrayList<Quadro>();
            int p = 0;
            while (buf.length - p >= 3) {
                if ((buf[p] & 0xFF) != 0xFE || (buf[p + 1] & 0xFF) != 0xDC || (buf[p + 2] & 0xFF) != 0xBA) {
                    p++;
                    continue;
                }
                if (buf.length - p < 7) break;
                int tipo = buf[p + 3] & 0xFF;
                int tam = (buf[p + 5] & 0xFF) << 8 | (buf[p + 6] & 0xFF);
                int extra = (tipo & 0x40) != 0 ? 1 : 2;
                if (tam < extra || tam > 4096) {
                    p++;
                    continue;
                }
                int fim = p + 7 + tam;
                if (fim >= buf.length) break;
                if ((buf[fim] & 0xFF) != 0xEF) {
                    p++;
                    continue;
                }
                int i = p + 7;
                int status = extra == 2 ? buf[i++] & 0xFF : 0;
                int seq = buf[i++] & 0xFF;
                saida.add(new Quadro(tipo, buf[p + 4] & 0xFF, status, seq, Arrays.copyOfRange(buf, i, fim)));
                p = fim + 1;
            }
            buf = Arrays.copyOfRange(buf, p, buf.length);
            return saida;
        }
    }
}
