# Bowl28

Appka na skladanie fit bowlov od [dvaosem](https://dvaosem.com): vyberieš suroviny, dostaneš návrhy bowlov, máš zbierku receptov s vlastnými fotkami a týždenný jedálniček s nákupným zoznamom.

Web: **[dvaosem.com/bowl28.html](https://dvaosem.com/bowl28.html)**

## Android

Android appka je tenký obal (WebView) okolo webu, takže väčšina zmien sa nasadzuje len na web. APK sa prestavuje iba pri zmene obalu.

- Stiahnuť: [bowl28.apk](https://github.com/dvaosem/bowl28/releases/latest/download/bowl28.apk)
- Prvá inštalácia je ručná (povoliť inštaláciu z neznámych zdrojov), ďalšie verzie ponúkne appka sama (dole na stránke).
- Fotky receptov sa ukladajú len v zariadení.

## Štruktúra

- `web/` webová appka (nahráva sa na dvaosem.com)
- `app/` Android projekt (Gradle, Kotlin)
- `.github/workflows/build-apk.yml` build APK a release `build-N` pri každom pushi mimo `web/` a dokumentácie
