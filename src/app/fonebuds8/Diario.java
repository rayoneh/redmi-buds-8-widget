// SPDX-License-Identifier: AGPL-3.0-or-later
// Parte do Widget Buds 8. Creditos e avisos no arquivo NOTICE; licenca completa em LICENSE.
package app.fonebuds8;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.Date;
import java.util.Locale;

/** Ultimas linhas da conversa com o fone, so na memoria. Enderecos Bluetooth saem mascarados. */
final class Diario {
    private static final int MAXIMO = 700;
    private static final ArrayDeque<String> LINHAS = new ArrayDeque<String>();
    private static String resultado = "";
    private static String[] enderecos = {};

    private Diario() {}

    static synchronized void linha(String s) {
        String hora = new SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(new Date());
        s = s.replaceAll("(?i)([0-9a-f]{2}:){5}[0-9a-f]{2}", "xx:xx:xx:xx:xx:xx");
        for (String e : enderecos) s = s.replaceAll("(?i)" + e, "xxxxxxxxxxxx");
        LINHAS.add(hora + " " + s);
        while (LINHAS.size() > MAXIMO) LINHAS.poll();
    }

    /** Se o app fechar sozinho, o proximo diagnostico conta onde foi. */
    static void vigiaQuedas(final android.content.Context c) {
        final Thread.UncaughtExceptionHandler antes = Thread.getDefaultUncaughtExceptionHandler();
        if (antes instanceof Vigia) return;
        Thread.setDefaultUncaughtExceptionHandler(new Vigia(c.getApplicationContext(), antes));
    }

    private static final class Vigia implements Thread.UncaughtExceptionHandler {
        private final android.content.Context c;
        private final Thread.UncaughtExceptionHandler antes;

        Vigia(android.content.Context c, Thread.UncaughtExceptionHandler antes) {
            this.c = c;
            this.antes = antes;
        }

        @Override public void uncaughtException(Thread t, Throwable e) {
            String s = android.util.Log.getStackTraceString(e);
            Guarda.p(c).edit().putString("queda", s.substring(0, Math.min(3000, s.length()))).commit();
            if (antes != null) antes.uncaughtException(t, e);
        }
    }

    /** O fone repete o proprio endereco nas respostas, inteiro, de tras pra frente ou com os pares trocados. */
    static synchronized void esconde(String endereco) {
        String[] h = endereco.split(":");
        if (h.length != 6) return;
        enderecos = new String[] {
            h[0] + h[1] + h[2] + h[3] + h[4] + h[5],
            h[5] + h[4] + h[3] + h[2] + h[1] + h[0],
            h[1] + h[0] + h[3] + h[2] + h[5] + h[4]};
    }

    static synchronized void resultado(String s) { resultado = s; }

    static synchronized void limpa() {
        LINHAS.clear();
        resultado = "";
    }

    static synchronized String texto() {
        StringBuilder b = new StringBuilder(resultado.isEmpty() ? "" : "RESULTADO: " + resultado + "\n\n");
        for (String s : LINHAS) b.append(s).append('\n');
        return b.toString();
    }
}
