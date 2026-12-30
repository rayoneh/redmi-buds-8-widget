// SPDX-License-Identifier: AGPL-3.0-or-later
// Parte do Widget Buds 8. Creditos e avisos no arquivo NOTICE; licenca completa em LICENSE.
package app.fonebuds8;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;
import android.view.KeyEvent;

/** Anterior, tocar/pausar e proxima: vale pra qualquer app de musica e nao depende do fone. */
public final class Teclas extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        int k = i.getIntExtra("tecla", 0);
        if (k == 0) return;
        AudioManager a = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, k));
        a.dispatchMediaKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, k));
    }
}
