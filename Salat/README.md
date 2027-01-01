# Salat

En «alt mulig»-app: når du åpner den, ser du alle mini-appene inni den og velger hvilken du vil inn på.

Bygget med Kotlin Multiplatform og Compose Multiplatform. Ting som bare kan gjøres i Swift, som varsler og signeringsinfo, ligger i Swift-delen.

## Mini-apper

Forsiden har to deler: **Appene dine** og **Verktøy**.

| Mini-app | Del | Hva den gjør |
| --- | --- | --- |
| Rise | Appene dine | Alarmer og varsler i grupper, med gjentakelser og slumring. Se [planen](docs/rise.md). |
| Kompis | Appene dine | Snakk med Gemini Live med stemmen, også med skjermen av. Samtalene lagres og kan fortsettes. Bruker `gemini-4-live`, og husker samtalen som tekst for å holde prisen nede. Kan i stedet bruke OpenRouter med tale til tekst, en språkmodell og tekst til tale hver for seg: hold inne en knapp for å snakke, så leses svaret opp setning for setning mens det skrives. Modellene velges i innstillingene for alle tre steg. Testene på forsiden viser tiden for hvert steg. |
| Ekko | Appene dine | Lyder og sitater fra YouTube Shorts, Snapchat Spotlight, poster på X og videoer på telefonen. Poster på X hentes gjennom [FxTwitter](https://github.com/FxEmbed/FxEmbed). Klipp ut biten du vil ha, gi den navn og lag spillelister. Spiller med skjermen av, og kan styres fra låseskjermen. |
| Brems | Appene dine | Mindre scrolling. En kort pause hver gang du åpner en app du vil bruke mindre, varsel etter 5 minutter, og en pause på 60 sekunder etter 10 minutter. Mål per app, f.eks. under 15 minutter Snapchat om dagen, med rekker, og statistikk for uke og måned. Harde grenser: mål kan sperre appen resten av dagen, sengetid sperrer om natta, og sperrer kan ikke skrus av mens de gjelder. Hver app kan få «To minutter til» to ganger per sperre, med minst 5 minutter mellom. Alt kan stilles inn. Bruker automasjoner i Snarveier med handlingen «Brems» (helst én per app, så Brems får navnet), som åpner Salat selv når appen må vente. Den kan også sperre appene en stund eller gi status, se oppsettet i Brems. |
| Kurs | Appene dine | Daglig logg på under ett minutt: Sleep Score, skjermstopp før 22, analog kveld, kvalitetsskjermtid, trening og Ship & Earn. Poeng, mål om 5 av 7 dager, ukesrekke med freezes, graf, heatmap, innsikt etter hver logg, ukesrapport og milepæler. Varsler 21:45 og om morgenen, og «Holdt app-sperrer» fylles ut fra Brems. Se [planen](docs/kurs.md). |
| Life | Appene dine | Viser hvor mange dager, uker, måneder og år du har igjen til du blir 80, med en rute for hver. Fødselsdatoen legges inn første gang og kan endres senere. Egen side med tall, og varsler om bursdag, uker, måneder, hver 100. og 1000. dag, hver 0,1 % av livet og hvor langt året har kommet, som kan skrus av ett for ett. |
| Fornyelse | Verktøy | Viser hvor lenge det er til appen må fornyes i SideStore. Salat varsler også dagen før. |
| Varseltest | Verktøy | Sender testvarsler og testalarmer, så du kan sjekke at varsler, alarmer og lyd virker. |

I Kompis kan du holde inne på en melding og velge **Vis meldingsinfo**. Nye svar gjennom OpenRouter lagrer modell, leverandør, omtrentlig TPS, latency, tokenforbruk og LLM-kostnad når tallene finnes. Talegjenkjenning og tid til lyd vises separat. Eldre meldinger har ikke målinger, og Gemini Live viser foreløpig bare modellnavnet og verktøyene som ble brukt.

Både Gemini Live og OpenRouter kan styre Rise: be Kompis om å liste, lage, endre, skru av eller slette alarmer. Kompis skal be om et muntlig ja før den sletter noe.

Gemini Live kan også søke med Google. Kildene og søkeforslagene fra Google vises under svaret så lenge appen er åpen, men lagres ikke, på grunn av vilkårene til Google. Google gir 5000 gratis søk i måneden på betalt nivå, delt mellom alt som bruker kontoen. Kompis teller sine egne søk og slår av nettsøk ved 4000. Nettsøk kan slås av i innstillingene.

Søkefeltet over samtalehistorikken søker i både titler og meldinger. Trykk på stjernen i listen eller inne i en samtale for å legge den til i favoritter. Favorittene ligger øverst og filtreres også når du søker.

Maskoten hilser når du åpner Kompis og når samtalen kobles til, viser tenkeprikker mens den tenker og hviler når mikrofonen er av. Trykk på figuren for små reaksjoner med sprett, hjerte og glimt. Bevegelsene bruker de eksisterende figurene; ansiktene er uendret.

Øverst i Kompis-innstillingene bytter du mellom Gemini Live og OpenRouter, og ser bare innstillingene for den du har valgt. For OpenRouter samler de modellvalg for tale til tekst, språkmodell og tekst til tale, samt språk, stemme og stemmestil. Under «Avansert» kan du for språkmodellen rangere valgte leverandører eller prioritere lavest latency, lavest pris eller automatisk valg. Separate makspriser for tokens inn og ut oppgis i USD per million tokens; tomt betyr ingen grense, og 0 betyr bare gratis. Prisgrensene sendes også fra LLM-testen. Lydendepunktene hos OpenRouter støtter foreløpig ikke disse leverandør- og prisvalgene. Alle endringer lagres med «Lagre», og et bytte gjelder fra neste samtale.


## Widgets

Widgetene ligger i én widget-utvidelse (`iosApp/SalatWidgets`), så de bare bruker én App-ID i SideStore. Hver widget har samme stil som mini-appen den hører til.

| Widget | Hvor | Hva den gjør |
| --- | --- | --- |
| Ekko: Lydbrett | Hjemskjermen | 4, 8 eller 12 lyder. Trykk på en lyd for å spille den uten å åpne appen. Velg lyder i Ekko med … og «Legg på lydbrettet». Er lydbrettet tomt, vises de nyeste lydene. |
| Ekko: Favorittlyd | Låseskjermen | Spiller én lyd. Hold inne widgeten for å velge hvilken. |
| Rise: Neste alarm | Hjemskjermen og låseskjermen | Når neste alarm ringer, og nedtelling til den. |
| Life: Livet i ruter | Hjemskjermen | En rute for hver måned fram til 80. |
| Life: Prosent | Hjemskjermen og låseskjermen | Hvor stor del av livet som er gått, og når neste hele prosent kommer. |
| Life: Året | Hjemskjermen | Hvor mye av året som er gått, med to desimaler og oppdatert hver time, og dagene som er igjen. |
| Life: Bursdag | Hjemskjermen og låseskjermen | Dager til neste bursdag, og en kake på selve dagen. |
| Kompis: Snakk nå | Hjemskjermen, låseskjermen og kontrollsenteret | Åpner Kompis og starter en samtale med en gang. |

Appen og widgetene deler data gjennom en app-gruppe. SideStore gir app-gruppen et nytt navn når den signerer appen, så Salat leser det riktige navnet fra signeringsfilen ([SharedFiles.swift](iosApp/Common/SharedFiles.swift)). Velg å beholde utvidelsene hvis SideStore spør når du installerer.

## Installere

Legg til SideStore-kilden og installer Salat derfra, som beskrevet i [README-en i roten](../README.md#installing-an-app-with-sidestore). Da kommer nye versjoner som oppdateringer i SideStore.

Påminnelsen om fornyelse flyttes hver gang du åpner Salat. Har du ikke åpnet Salat siden SideStore fornyet den, kan du derfor få påminnelsen selv om appen allerede er fornyet.

## Oppsett

```
Salat/
├── shared/                  Kotlin: all UI og logikk
│   └── src/
│       ├── commonMain/      Felles kode: forsiden (ui/), mini-appene (apps/) og logoer (composeResources/)
│       ├── iosMain/         Kobler Compose-UI-et til iOS
│       └── desktopMain/     Forhåndsvisning på Linux
└── iosApp/
    ├── Salat/               Swift: oppstart, varsler, alarmer, lyd og signeringsinfo
    ├── SalatWidgets/        Widgetene, i SwiftUI
    └── Common/              Swift-kode som både appen og widgetene bruker
    └── project.yml          XcodeGen-oppsett for Xcode-prosjektet
```

- **Kotlin snakker med Swift** gjennom grensesnittet `NativeBridge` ([NativeBridge.kt](shared/src/commonMain/kotlin/no/jodal/salat/NativeBridge.kt)). Swift implementerer det i [IosNativeBridge.swift](iosApp/Salat/IosNativeBridge.swift).
- **Ekko henter lyd fra YouTube med [YouTubeKit](https://github.com/alexeichhorn/YouTubeKit)**, som legges til som Swift-pakke i [project.yml](iosApp/project.yml). Slutter YouTube-henting å virke, er det ofte nok å bygge på nytt, så den nyeste versjonen av YouTubeKit blir med.
- **Xcode-prosjektet ligger ikke i repoet.** Det genereres fra [project.yml](iosApp/project.yml) med XcodeGen når appen bygges.
- **Testene** kjøres med `./gradlew :shared:desktopTest`.
- **Appen bygges i GitHub Actions** ([salat.yml](../.github/workflows/salat.yml)) ved hver push til `main` som endrer noe i `Salat/`.

## Legge til en mini-app

1. Lag en ny fil i `shared/src/commonMain/kotlin/no/jodal/salat/apps/`. Bruk [Varseltest.kt](shared/src/commonMain/kotlin/no/jodal/salat/apps/Varseltest.kt) som mal.
   Gi den en farge fra `SalatColors` i [Theme.kt](shared/src/commonMain/kotlin/no/jodal/salat/ui/Theme.kt), og velg om den hører til under «Appene dine» eller «Verktøy».
2. Legg den til i listen `miniApps` i [MiniApp.kt](shared/src/commonMain/kotlin/no/jodal/salat/MiniApp.kt).
3. Trenger den noe fra iOS som Kotlin ikke kan gjøre, legg til en funksjon i `NativeBridge` og implementer den i Swift.

## Forhåndsvise på Linux

Du trenger JDK 21. Da kan du åpne UI-et i et vindu:

```sh
./gradlew :shared:run
```

Forhåndsvisningen later som appen går ut om 6 dager, og varsler skrives bare ut i terminalen.
