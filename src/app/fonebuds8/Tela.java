// SPDX-License-Identifier: AGPL-3.0-or-later
// Parte do Widget Buds 8. Creditos e avisos no arquivo NOTICE; licenca completa em LICENSE.
package app.fonebuds8;

import android.app.Activity;
import android.app.AlertDialog;
import android.bluetooth.BluetoothDevice;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import app.fonebuds8.proto.Estado;
import java.util.List;

/** Tela do app: o que nao cabe no widget, os ajustes e o diagnostico. */
public final class Tela extends Activity implements Runnable {
    private static final String[] FORCAS_CANCELA = {"Equilibrado", "Leve", "Forte"};
    private static final String[] FORCAS_AMBIENTE = {"Normal", "Voz", "Ambiente"};
    private static final String[] SONS = {"Equilibrado", "Agudos", "Graves", "Voz", "Volume"};
    private static final int[] COD_SONS = {0x15, 0x06, 0x05, 0x01, 0x07};
    private static final int[] MODOS = {Estado.CANCELA, Estado.AMBIENTE, Estado.DESLIGADO};

    private LinearLayout tudo, cartaoPermissao, linhaForca;
    private TextView nome, situacao, bateria, rotuloForca, relatorio, bDiagnostico, bCopiar, bEnviar;
    private final TextView[] bModo = new TextView[3], bForca = new TextView[3], bSom = new TextView[5];

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Diario.vigiaQuedas(this);
        String queda = Guarda.p(this).getString("queda", "");
        if (!queda.isEmpty()) Diario.linha("o app fechou sozinho antes: " + queda);
        ScrollView rola = new ScrollView(this);
        rola.setFitsSystemWindows(true);
        tudo = new LinearLayout(this);
        tudo.setOrientation(LinearLayout.VERTICAL);
        tudo.setPadding(dp(16), dp(16), dp(16), dp(32));
        rola.addView(tudo);
        setContentView(rola);

        cartaoPermissao = cartao("Falta uma permissão");
        texto(cartaoPermissao, "O Android precisa que você deixe o app falar com aparelhos próximos. É só isso que ele usa pra achar o fone.", 14, false);
        linha(cartaoPermissao, botao("Permitir", new Runnable() { @Override public void run() { pedePermissao(true); } }));

        LinearLayout c = cartao(null);
        nome = texto(c, "", 20, true);
        situacao = texto(c, "", 14, false);
        bateria = texto(c, "", 18, true);
        linha(c, acao("Atualizar", Servico.ATUALIZA, 0),
            botao("Pôr o widget na tela", new Runnable() {
                @Override public void run() {
                    if (!Compat.pedeWidget(Tela.this)) avisa("Segure um espaço vazio da tela inicial, toque em Widgets e procure Widget Buds 8.");
                }
            }));

        c = cartao("Controle de ruído");
        String[] nomes = {"Cancelar ruído", "Som ambiente", "Desligado"};
        for (int i = 0; i < 3; i++) bModo[i] = acao(nomes[i], Servico.MODO, MODOS[i]);
        linha(c, bModo);
        rotuloForca = texto(c, "", 13, false);
        for (int i = 0; i < 3; i++) {
            final int f = i;
            bForca[i] = botao("", new Runnable() {
                @Override public void run() {
                    int m = Guarda.p(Tela.this).getInt("modo", -1);
                    if (m > 0) manda(Servico.FORCA, m, f);
                }
            });
        }
        linhaForca = linha(c, bForca);

        c = cartao("Som");
        for (int i = 0; i < 5; i++) bSom[i] = acao(SONS[i], Servico.SOM, COD_SONS[i]);
        linha(c, bSom[0], bSom[1], bSom[2]);
        linha(c, bSom[3], bSom[4]);

        c = cartao("Achar o fone");
        texto(c, "Toca um som alto. Tire o fone do ouvido antes.", 14, false);
        linha(c, apito("Esquerdo", 1), apito("Direito", 2), acao("Parar", Servico.PARA_APITO, 0));

        c = cartao("Ajustes");
        Switch s = new Switch(this);
        s.setText("Manter ligado ao fone");
        s.setTextSize(15);
        s.setMinHeight(dp(48));
        s.setChecked(Guarda.manter(this));
        s.setOnCheckedChangeListener(new CompoundButton.OnCheckedChangeListener() {
            @Override public void onCheckedChanged(CompoundButton x, boolean sim) {
                Guarda.p(Tela.this).edit().putBoolean("manter", sim).apply();
                if (Compat.podeBluetooth(Tela.this)) manda(Servico.ATUALIZA, 0, 0);
            }
        });
        c.addView(s, new LinearLayout.LayoutParams(-1, -2));
        texto(c, "Ligado: a bateria se atualiza sozinha, com um aviso fixo e sem som. Se o app da Xiaomi parar de controlar o fone, desligue aqui.", 13, false);
        texto(c, "No Poco, ative também Início automático na página do app, senão o widget só atualiza quando você tocar nele.", 13, false);
        linha(c, botao("Página do app", new Runnable() {
                @Override public void run() {
                    startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
                }
            }), botao("Escolher outro fone", new Runnable() { @Override public void run() { escolhe(); } }));

        c = cartao("Diagnóstico");
        texto(c, "Com o fone conectado e no ouvido: testa tudo, troca os modos de ruído por alguns segundos e volta pro seu. Leva até um minuto. Quando terminar, os botões de copiar e compartilhar aparecem.", 14, false);
        bDiagnostico = acao("Fazer diagnóstico", Servico.DIAGNOSTICO, 0);
        linha(c, bDiagnostico);
        bCopiar = botao("Copiar", new Runnable() {
                @Override public void run() {
                    ((ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Diagnóstico", Diario.texto()));
                    avisa("Copiado");
                }
            });
        bEnviar = botao("Compartilhar", new Runnable() {
                @Override public void run() {
                    startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_TEXT, Diario.texto()), "Compartilhar diagnóstico"));
                }
            });
        linha(c, bCopiar, bEnviar);
        relatorio = texto(c, "", 11, false);
        relatorio.setTypeface(Typeface.MONOSPACE);
        relatorio.setTextIsSelectable(true);

        texto(tudo, "App não oficial, sem ligação com a Xiaomi. Código aberto sob a licença AGPL-3.0, com partes do redmi-buds-bar e do Gadgetbridge.", 12, false);
        if (b == null) pedePermissao(false);
    }

    @Override protected void onResume() {
        super.onResume();
        Guarda.tela = this;
        run();
        if (Compat.podeBluetooth(this) && Guarda.ligacao == Guarda.NADA && !Guarda.ocupado) manda(Servico.ATUALIZA, 0, 0);
    }

    @Override protected void onPause() {
        Guarda.tela = null;
        super.onPause();
    }

    private void pedePermissao(boolean insiste) {
        if (Build.VERSION.SDK_INT < 31) return;
        if (Compat.podeBluetooth(this) && !insiste) return;
        if (insiste && !shouldShowRequestPermissionRationale(Compat.CONECTAR) && Guarda.p(this).getBoolean("pediu", false)) {
            startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())));
            return;
        }
        requestPermissions(Build.VERSION.SDK_INT >= 33 ? new String[] {Compat.CONECTAR, Compat.AVISAR} : new String[] {Compat.CONECTAR}, 1);
    }

    @Override public void onRequestPermissionsResult(int r, String[] p, int[] g) {
        Guarda.p(this).edit().putBoolean("pediu", true).apply();
        Guarda.mostra(this);
    }

    /** Redesenha com o que esta na Guarda. */
    @Override public void run() {
        SharedPreferences p = Guarda.p(this);
        boolean pode = Compat.podeBluetooth(this);
        cartaoPermissao.setVisibility(pode ? View.GONE : View.VISIBLE);
        BluetoothDevice d = pode ? Aparelho.fone(this) : null;
        nome.setText(d == null ? getString(R.string.fone) : Aparelho.nome(d));
        situacao.setText(pode ? Guarda.situacao(this) : "Sem permissão ainda");

        int geral = p.getInt("geral", -1);
        bateria.setText(geral >= 0 ? "Fone " + geral + "%" : "Esq. " + nivel(p, "esq") + "   Dir. " + nivel(p, "dir") + "   Estojo " + nivel(p, "estojo"));

        boolean completo = Guarda.ligacao == Guarda.COMPLETO;
        int modo = Guarda.alvo >= 0 ? Guarda.alvo : completo ? p.getInt("modo", -1) : -1;
        for (int i = 0; i < 3; i++) marca(bModo[i], MODOS[i] == modo);
        boolean temForca = completo && modo > 0;
        rotuloForca.setVisibility(temForca ? View.VISIBLE : View.GONE);
        linhaForca.setVisibility(temForca ? View.VISIBLE : View.GONE);
        if (temForca) {
            rotuloForca.setText(modo == Estado.CANCELA ? "Intensidade do cancelamento" : "Tipo de som ambiente");
            int f = p.getInt(modo == Estado.CANCELA ? "fc" : "fa", -1);
            for (int i = 0; i < 3; i++) {
                bForca[i].setText((modo == Estado.CANCELA ? FORCAS_CANCELA : FORCAS_AMBIENTE)[i]);
                marca(bForca[i], i == f);
            }
        }
        for (int i = 0; i < 5; i++) marca(bSom[i], completo && p.getInt("som", -1) == COD_SONS[i]);
        boolean testando = Guarda.diagnosticando;
        bDiagnostico.setEnabled(!testando);
        bDiagnostico.setText(testando ? "Testando, espere terminar…" : "Fazer diagnóstico");
        bCopiar.setVisibility(testando ? View.INVISIBLE : View.VISIBLE);
        bEnviar.setVisibility(testando ? View.INVISIBLE : View.VISIBLE);
        relatorio.setText(testando ? "" : Diario.texto());
    }

    private static String nivel(SharedPreferences p, String k) {
        int n = p.getInt(k, -1);
        return n < 0 ? "--" : n + "%" + (p.getBoolean(k + "C", false) ? " ⚡" : "");
    }

    private void manda(String acao, int a, int b) {
        if (!Compat.podeBluetooth(this)) {
            pedePermissao(true);
            return;
        }
        Compat.iniciaServico(this, Servico.pedido(this, acao, a, b));
    }

    private void escolhe() {
        final List<BluetoothDevice> l = Aparelho.pareados(this);
        if (l.isEmpty()) {
            avisa("Nenhum aparelho pareado. Pareie o fone nas configurações de Bluetooth.");
            return;
        }
        String[] n = new String[l.size()];
        for (int i = 0; i < n.length; i++) n[i] = Aparelho.nome(l.get(i));
        new AlertDialog.Builder(this).setTitle("Qual é o seu fone?").setItems(n, new DialogInterface.OnClickListener() {
            @Override public void onClick(DialogInterface x, int i) {
                Guarda.p(Tela.this).edit().putString("endereco", l.get(i).getAddress()).remove("jeito").apply();
                manda(Servico.SAI, 0, 0);
                tudo.postDelayed(new Runnable() { @Override public void run() { manda(Servico.ATUALIZA, 0, 0); } }, 800);
            }
        }).show();
    }

    // ---- pecas da tela ----

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private void avisa(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    private LinearLayout cartao(String titulo) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        c.setBackgroundResource(R.drawable.fundo_cartao);
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(12);
        tudo.addView(c, lp);
        if (titulo != null) texto(c, titulo, 16, true);
        return c;
    }

    private TextView texto(LinearLayout em, String s, int tam, boolean forte) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(tam);
        t.setTextColor(getColor(forte ? R.color.texto : R.color.texto2));
        if (forte) t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(3), 0, dp(3));
        em.addView(t, new LinearLayout.LayoutParams(-1, -2));
        return t;
    }

    private TextView botao(String s, final Runnable r) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(14);
        t.setTextColor(getColor(R.color.texto));
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(48));
        t.setPadding(dp(6), dp(6), dp(6), dp(6));
        t.setBackgroundResource(R.drawable.pilula);
        t.setClickable(true);
        t.setFocusable(true);
        t.setOnClickListener(new View.OnClickListener() { @Override public void onClick(View v) { r.run(); } });
        return t;
    }

    private TextView acao(String s, final String acao, final int a) {
        return botao(s, new Runnable() { @Override public void run() { manda(acao, a, 0); } });
    }

    private TextView apito(String s, final int lado) {
        return botao(s, new Runnable() {
            @Override public void run() {
                new AlertDialog.Builder(Tela.this).setMessage("O fone está fora do ouvido? O som é alto.")
                    .setNegativeButton("Cancelar", null)
                    .setPositiveButton("Tocar", new DialogInterface.OnClickListener() {
                        @Override public void onClick(DialogInterface d, int i) { manda(Servico.APITA, lado, 0); }
                    }).show();
            }
        });
    }

    private LinearLayout linha(LinearLayout em, View... v) {
        LinearLayout l = new LinearLayout(this);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8);
        for (int i = 0; i < v.length; i++) {
            LinearLayout.LayoutParams q = new LinearLayout.LayoutParams(0, -1, 1);
            if (i > 0) q.leftMargin = dp(8);
            l.addView(v[i], q);
        }
        em.addView(l, lp);
        return l;
    }

    private void marca(TextView t, boolean sim) {
        t.setBackgroundResource(sim ? R.drawable.pilula_ativa : R.drawable.pilula);
        t.setSelected(sim);
    }
}
