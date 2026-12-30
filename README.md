# Widget Buds 8: widget Android para o Redmi Buds 8

Veja a bateria do Redmi Buds 8 e troque o modo de ruído direto da tela inicial do Android, sem abrir app nenhum.

**[⬇️ Baixar o APK 1.1](https://github.com/rayoneh/redmi-buds-8-widget/raw/main/apk/Widget-Buds-8-1.1.apk)** · **[English below](#english)**

![Ilustração do widget nos temas claro e escuro, com bateria, botões de música e modos de ruído](docs/ilustracao-widget.png)

*Imagem ilustrativa, não é uma captura de tela.*

> App **não oficial**, sem ligação com a Xiaomi. Nasceu porque eu sentia falta de um widget no app Xiaomi Earbuds.

## O que ele faz

**No widget**
- Bateria do lado esquerdo, do direito e do estojo
- Modo de ruído: ANC, Ambiente ou Desligado
- Botões de música: anterior, tocar ou pausar e próxima
- Tema claro e escuro, junto com o do celular

**No app**
- Som: Equilibrado, Agudos, Graves, Voz ou Volume
- Intensidade do ANC e tipo de som ambiente
- Achar o fone, com um som alto em cada lado
- Diagnóstico, pra descobrir o que funciona no seu aparelho

Não tem anúncio nem conta, e o app nem pede permissão de internet.

## Onde foi testado

| Fone | Celular | Sistema | Data |
| --- | --- | --- | --- |
| Redmi Buds 8 (o modelo comum) | POCO F7 | Android 17, HyperOS 4 | 30/12/2026 |

| Função | Resultado nesse teste |
| --- | --- |
| Bateria | ✅ Funcionou |
| Modo de ruído | ✅ Funcionou |
| Troca de som | ✅ Funcionou |
| Achar o fone | ✅ Funcionou |
| Botões de música | ✅ Funcionou |
| Intensidade do ANC e tipo de som ambiente | Ainda não confirmado |

**Nenhum outro celular ou fone foi testado**, nem o Redmi Buds 8 Lite, Active ou Pro. O app instala a partir do Android 8.0 e reconhece fones com "Redmi Buds", "Xiaomi Buds" ou "POCO Buds" no nome, mas isso não quer dizer que funcione com eles. Se você testar, [conte como foi](https://github.com/rayoneh/redmi-buds-8-widget/issues/new/choose).

## Como instalar

1. Pareie o fone com o celular nas configurações de Bluetooth, se ainda não fez isso.
2. No celular, [baixe o APK](https://github.com/rayoneh/redmi-buds-8-widget/raw/main/apk/Widget-Buds-8-1.1.apk).
3. Abra o arquivo. Se o Android pedir, permita instalar apps dessa fonte.
4. Abra o **Widget Buds 8** e permita o acesso a aparelhos próximos. É assim que ele fala com o fone.
5. Toque em **Pôr o widget na tela**. Se não aparecer nada, segure um espaço vazio da tela inicial, toque em **Widgets** e procure Widget Buds 8.
6. Em celulares Xiaomi, Redmi e POCO, toque em **Página do app** e ative **Início automático**. Sem isso, o widget pode só atualizar quando você tocar nele.

## O que saber antes

- O app está só em português.
- Com **Manter ligado ao fone** ativo, aparece um aviso fixo e sem som nas notificações. É ele que deixa a bateria se atualizar sozinha.
- Se o app da Xiaomi parar de controlar o fone, desligue **Manter ligado ao fone**.
- Se o controle do fone não abrir no seu aparelho, o app tenta mostrar pelo menos a bateria.
- Ele não está na Play Store e não se atualiza sozinho. As versões novas saem na pasta [apk](apk).
- SHA-256 do APK 1.1: `31e6cd214b555b2bdbfbaeb63f62a598126d6725e34975790f8d45f9e4a4ac41`

## Testou em outro celular ou fone?

[Abra uma issue](https://github.com/rayoneh/redmi-buds-8-widget/issues/new/choose) com o modelo do fone, o do celular, a versão do Android e o que funcionou ou não. Vale contar também quando dá tudo certo.

O texto do botão **Fazer diagnóstico** ajuda muito. O app esconde o endereço Bluetooth do fone, mas o texto mostra o nome do fone e o modelo do celular. **Leia antes de colar, porque as issues são públicas.**

## Montar a partir do código

No Ubuntu 24.04:

```sh
sudo apt install openjdk-21-jdk-headless aapt apksigner zipalign dalvik-exchange libandroid-23-java android-framework-res
SENHA='uma senha sua' ./monta.sh
```

O APK sai em `saida/`, assinado com uma chave sua. Por isso ele não instala por cima do APK publicado aqui: desinstale um antes de instalar o outro.

Pra testar o protocolo sem o fone:

```sh
mkdir -p t && javac -d t src/app/fonebuds8/proto/*.java test/Testes.java && java -cp t Testes
```

## Créditos e licença

O jeito de falar com o fone foi portado do [redmi-buds-bar](https://github.com/ChristianVeneko/redmi-buds-bar), de ChristianVeneko, que por sua vez portou do [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge) (Copyright (C) 2024 Jonathan Gobbo e colaboradores do Gadgetbridge). Sem o trabalho deles, este widget não existiria.

Licença [AGPL-3.0-or-later](LICENSE), a mesma dos projetos de origem. Você pode usar, mudar e passar adiante, desde que ofereça também o código com a mesma licença. Os avisos completos estão no [NOTICE](NOTICE).

Xiaomi, Redmi, POCO e HyperOS são marcas dos seus donos. Use por sua conta e risco.

---

<a id="english"></a>

# English: Android home screen widget for Redmi Buds 8

Check your Redmi Buds 8 battery and switch the noise mode right from the Android home screen, without opening any app.

**[⬇️ Download the APK 1.1](https://github.com/rayoneh/redmi-buds-8-widget/raw/main/apk/Widget-Buds-8-1.1.apk)**

*The picture at the top is an illustration, not a screenshot.*

> **Unofficial** app, not affiliated with Xiaomi. I made it because I missed having a widget in the Xiaomi Earbuds app.

## What it does

**On the widget**
- Battery for the left earbud, right earbud and case
- Noise mode: ANC, Transparency (*Ambiente*) or Off (*Desligado*)
- Music buttons: previous, play or pause, next
- Light and dark theme, following your phone

**In the app**
- Sound presets: Balanced, Treble, Bass, Voice or Volume
- ANC strength and transparency type
- Find my earbuds, with a loud sound on each side
- A diagnostic, to see what works on your device

No ads and no account, and the app doesn't even request the internet permission.

## Tested on

| Earbuds | Phone | System | Date |
| --- | --- | --- | --- |
| Redmi Buds 8 (the standard model) | POCO F7 | Android 17, HyperOS 4 | Dec 30, 2026 |

| Feature | Result in that test |
| --- | --- |
| Battery | ✅ Worked |
| Noise mode | ✅ Worked |
| Sound presets | ✅ Worked |
| Find my earbuds | ✅ Worked |
| Music buttons | ✅ Worked |
| ANC strength and transparency type | Not confirmed yet |

**No other phone or earbuds have been tested**, including the Redmi Buds 8 Lite, Active and Pro. The app installs on Android 8.0 and later and recognizes earbuds with "Redmi Buds", "Xiaomi Buds" or "POCO Buds" in their name, but that doesn't mean it works with them. If you try it, [tell me how it went](https://github.com/rayoneh/redmi-buds-8-widget/issues/new/choose).

## How to install

1. Pair the earbuds with your phone in the Bluetooth settings, if you haven't yet.
2. On your phone, [download the APK](https://github.com/rayoneh/redmi-buds-8-widget/raw/main/apk/Widget-Buds-8-1.1.apk).
3. Open the file. If Android asks, allow installing apps from that source.
4. Open **Widget Buds 8** and allow access to nearby devices. That is how it talks to the earbuds.
5. Tap **Pôr o widget na tela** (add the widget). If nothing shows up, long-press an empty spot on the home screen, tap **Widgets** and look for Widget Buds 8.
6. On Xiaomi, Redmi and POCO phones, tap **Página do app** (app info) and turn on **Autostart**. Without it, the widget may only refresh when you tap it.

## Good to know

- The app is in Brazilian Portuguese only.
- While **Manter ligado ao fone** (stay connected to the earbuds) is on, a silent, permanent notification is shown. It is what lets the battery refresh by itself.
- If the Xiaomi app stops controlling the earbuds, turn **Manter ligado ao fone** off.
- If the earbuds' controls can't be opened on your device, the app tries to show at least the battery.
- It isn't on the Play Store and doesn't update itself. New versions are published in the [apk](apk) folder.
- SHA-256 of APK 1.1: `31e6cd214b555b2bdbfbaeb63f62a598126d6725e34975790f8d45f9e4a4ac41`

## Tried another phone or earbuds?

[Open an issue](https://github.com/rayoneh/redmi-buds-8-widget/issues/new/choose) with the earbuds model, phone model, Android version and what did or didn't work. Reports that everything works are welcome too.

The text from the **Fazer diagnóstico** (run diagnostic) button helps a lot. The app hides the earbuds' Bluetooth address, but the text shows the earbuds' name and your phone model. **Read it before pasting, because issues are public.**

## Build from source

On Ubuntu 24.04:

```sh
sudo apt install openjdk-21-jdk-headless aapt apksigner zipalign dalvik-exchange libandroid-23-java android-framework-res
SENHA='your own password' ./monta.sh
```

The APK is written to `saida/`, signed with your own key. That means it can't be installed over the APK published here: uninstall one before installing the other.

## Credits and license

The way it talks to the earbuds was ported from [redmi-buds-bar](https://github.com/ChristianVeneko/redmi-buds-bar) by ChristianVeneko, which in turn was ported from [Gadgetbridge](https://codeberg.org/Freeyourgadget/Gadgetbridge) (Copyright (C) 2024 Jonathan Gobbo and the Gadgetbridge contributors). This widget wouldn't exist without their work.

Licensed under [AGPL-3.0-or-later](LICENSE), like the projects it comes from. You may use, change and share it, as long as you also offer the source code under the same license. Full notices are in [NOTICE](NOTICE).

Xiaomi, Redmi, POCO and HyperOS are trademarks of their respective owners. Use at your own risk.
