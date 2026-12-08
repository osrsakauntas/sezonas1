# Lietuviski metu laikai

Paper 1.21.4 pluginas, pridedantis keturiu sezonu cikla, tikra aplinkos ir
zaidejo kuno temperatura, sezoninius paseliu apribojimus bei fiziskai dedama
ir pavasari istirpstanti sniega.

## Kaip veikia sezonai

- Sezonai eina tvarka: **pavasaris → vasara → ruduo → ziema → pavasaris**.
- Pagal nutylejima kiekvienas sezonas trunka 7 realaus laiko dienas. Dabartinis
  sezonas ir jo pabaigos laikas saugomi `season-state.yml`, todel ciklas tesiames
  ir po serverio perkrovimo ar isjungimo.
- Sezono pradzioje pasauliui parenkama audros tikimybe pagal `config.yml`.
  Ziema, kai ijungtas sniego kaupimas, audra palaikoma ir tankios snaiges rodomos
  virs zaideju. Pagal nutylejima kas 3 sekundes aplink kiekviena zaideja
  patikrinama 18 atsitiktiniu vietu: ant tinkamu naturaliu pavirsiu dedami arba
  pastorinami sniego sluoksniai iki 8 lygiu. Sniegas neatsiranda ant pastatu,
  augalu ar kitu bloku. Jis kaupiasi zaideju lankomose vietose, o visas pasaulis
  fone neskenuojamas.
- Pavasarį, vasarą ir rudenį užkrautų chunk'ų paviršiuje palaipsniui tirpsta
  sniegas (išskyrus snieguotus biomus) ir įprastas bei trapus ledas. Kas dvi
  sekundes pakeičiama iki 32 blokų ar sniego sluoksnių. Žiemą atviri vandens
  šaltiniai pamažu užšąla nuo krantų ir ledo kraštų.
- Vienas sezonas galioja visuose pasirinktose pasauliuose. Tuscias `worlds`
  sarasas pagal nutylejima reiskia visus `NORMAL` pasaulius.

Sezonas veikia ne vien kaip pavadinimas ar dekoracija: jis keicia oru tikimybe,
sniego kaupimasi, paseliu augimo salygas ir temperatura. Serverio dienos/nakties
ciklas bei biome nera perrasomi, todel pasaulio statiniai ir naturalios biome
savybes lieka nepazeistos.

Medziu lapu blokai ir biomai neperrasomi, o sezonu akcentai vietoje atsitiktiniu
dekoratyviu ivykiu duoda praktines naudos ukiui ir gyvuliu augintojams:

- **Pavasari bites apdulkina paselius.** Kai salia naturaliai bandomo auginti
  paselio yra bite, jo augimo sekmes tikimybe padideja 20 procentiniu punktu
  (iki 100 %). Pagal nutylejima bites ieskomos 8 bloku spinduliu.
- **Vasara greiciau auga veisiamu gyvuliu jaunikliai.** Breeding metu atsiradusio
  jauniklio likusi augimo trukme sumazinama perpus, tad gyvuliai greiciau tampa
  suauge ir tinkami ukiui.
- **Rudeni gausesnis derlius.** Nuskynus pilnai subrendusius kviecius, morkas,
  bulves, burokelius, melionus ar moliugus, yra 25 % tikimybe gauti viena
  papildoma atitinkama derliaus vieneta. Papildomas vienetas pridedamas prie
  iprasto Minecraft grobio; seklu ar kitu netinkamu daiktu jis nekeicia.
- **Ziema** lieka daznesnis snygis ir sniego kaupimasis, o atviri paseliai
  sustabdomi; siltoje, sviesioje vietoje po stogu jie gali augti.

Pavasario apdulkinimas ir derliaus bonusas taikomi tik nustatytuose valdomuose
pasauliuose. Visos naujos mechanikos turi atskirus `seasonal-benefits` nustatymus.

## Paseliai ir ziemos ukininkavimas

Pluginas reaguoja i naturalius Minecraft paseliu augimo bandymus. `crop-growth`
reiksme nuo `0.0` iki `1.0` yra tikimybe, kad konkretus augimo bandymas pavyks:

- pavasari numatytasis augimas yra 80 %, vasara 100 %, rudeni 55 %;
- ziema atvirame lauke paseliai neauga;
- ziema po stogu paselis auga tik jei gauna pakankamai sviesos ir yra siltoje
  vietoje: arti veikiancio lauzo, krosnies, rukyklos ar kito silumos saltinio,
  arba turi labai stipru apsvietima.

Tai papildomai riboja tikimybe kiekvienam naturaliam augimo ivykiui, todel
vanduo, apsvietimas ir iprasti Minecraft augimo reikalavimai vis dar svarbus.
Pluginas neuzaugina paseliu pats ir nekeicia ju stadiju tiesiogiai.

## Temperatura ir isgyvenimas

Zaidejas kiekviena sekunde veikianciame pasaulyje virsuje, bossbar juostoje, mato
savo kuno temperatura, busena ir aplinkos temperatura. Juostos spalva keiciasi
pagal temperatura, o jos uzpildymas rodo temperatura intervale nuo -20 iki 50 °C.
Temperatura keiciasi palaipsniui, ne akimirksniu. Aplinkos temperatura skaiciuojama
is siu veiksniu:

- sezono bazines temperaturos ir biome temperaturos;
- aukscio, audros, pastoges ir aplinkiniu silumos saltiniu;
- apsauginiu rubu. Oda geriausiai saugo nuo salcio; metaliniai sarvai suteikia
  tik nedidele izoliacija.
- Vandenyje jaučiama temperatūra sumažėja 10 °C, o žiemą dar 12 °C; temperatūra
  artėja prie šio tikslo greičiau. Išlipus žaidėjas dar 60 sekundžių lieka šlapias,
  todėl jaučiama temperatūra būna 4 °C mažesnė. Tai supaprastintas jaučiamos
  temperatūros modelis, ne tikros žmogaus kūno temperatūros matavimas.

Kai kunas atsalta zemiau `freeze-start-c`, pradeda kauptis vanilla uzsalimo
indikatorius. Jei temperatura ilgai laikosi zemiau `cold-damage-c`, zaidejas
periodiskai gauna zalos. Taip pat numatytas perkaitimo zalos slenkstis.
Siluma galima rasti salia veikiancio lauzo, krosnies, rukyklos, lavos ar ugnies;
neveikiantys ir sviesos neskleidziantys irenginiai nesildo.

## Idiegimas ir valdymas

1. Pluginas skirtas **Paper 1.21.4** ir **Java 21** serveriui.
2. Sukompiliuokite projekta Gradle ir idekite sugeneruota JAR i `plugins/`.
3. Paleiskite serveri; pirma karta bus sukurtas `plugins/LietuviskiMetuLaikai/config.yml`.
4. Perkraukite serveri pakeitus konfiga, kad nauji nustatymai butu pritaikyti.

Komandos:

- `/metu` arba `/metu status` – dabartinis sezonas ir iki kito sezono likusios dienos.
- `/sezonai info` (taip pat `/metu info`) – trumpa kiekvieno metų laiko ir temperatūros mechanikų apžvalga; administratoriaus teisės nereikia.
- `/metu kita` – nedelsiant perjungia i kita sezona.
- `/metu nustatyti ziema` – nustato sezona; galimos reiksmes `pavasaris`,
  `vasara`, `ruduo`, `ziema` (taip pat tinka enum pavadinimai angliskai).

Sezono keitimo komandoms reikia `metulaikai.admin` teises (pagal nutylejima OP).

## PlaceholderAPI placeholderiai

PlaceholderAPI yra pasirenkama priklausomybe. Jei ji idiegta, pluginas automatiskai
uzregistruoja `metulaikai` expansion. Jei PlaceholderAPI neinstaliuota, metu laiku
pluginas veikia iprastai, tik placeholderiai nebus prieinami.

| Placeholderis | Reiksme |
|---|---|
| `%metulaikai_sezonas%` | Dabartinis sezonas lietuviskai, su sezono spalva. |
| `%metulaikai_kitas_sezonas%` | Kitas sezonas cikle, su to sezono spalva. |
| `%metulaikai_liko_dienu%` | Iki sezono pabaigos likusiu dienu skaicius. |
| `%metulaikai_liko_laiko%` | Iki sezono pabaigos likes laikas formatu `d. val. min.` |
| `%metulaikai_pabaigos_laikas%` | Sezono pabaigos laikas serverio laiko juostoje (`yyyy-MM-dd HH:mm:ss`). |
| `%metulaikai_pabaigos_unix%` | Sezono pabaigos Unix laiko zyme sekundemis. |
| `%metulaikai_sezono_trukme_dienomis%` | Konfiguruota sezono trukme dienomis. |
| `%metulaikai_temperatura%` | Prisijungusio zaidejo kuno temperatura °C. |
| `%metulaikai_aplinkos_temperatura%` | Prisijungusio zaidejo apskaiciuota aplinkos temperatura °C. |
| `%metulaikai_temperaturos_busena%` | Žaidėjo būsena: `ŠALTA`, `VĖSU`, `GERA` arba `KARŠTA`. |

Temperaturos placeholderiai rodo tuscia reiksme, kai uzklausa neturi prisijungusio
zaidejo konteksto. Angliski parametru aliasai taip pat palaikomi, pvz.
`%metulaikai_current_season%`, `%metulaikai_next_season%` ir
`%metulaikai_remaining_days%`.

Sezono pavadinimu placeholderiai grazina Minecraft spalvos koda kartu su tekstu:
pavasaris zalias (`&a`), vasara geltonas (`&e`), ruduo auksinis (`&6`), o ziema
aqua spalvos (`&b`). PlaceholderAPI grazina siuos kodus kaip `§` spalvos kodus;
ju atvaizdavimas priklauso nuo pluginu, kuriuose placeholderiai naudojami.

## Svarbiausi nustatymai

| Nustatymas | Reiksme | Paskirtis |
|---|---:|---|
| `season-duration-days` | `7` | Vieno sezono trukme realaus laiko dienomis; maziausiai 1. |
| `worlds` | `[]` | Konkretus pasauliu sarasas; tuscias sarasas apima NORMAL pasaulius. |
| `weather.enabled` | `true` | Ar sezono pradzioje parinkti sezoninius orus. |
| `weather.storm-chance.*` | `0.18–0.55` | Audros tikimybe atitinkamo sezono pradzioje. |
| `weather.snow-accumulation` | `true` | Ar ziemos audros metu kaupti sniega. |
| `weather.snowfall-interval-seconds` | `3` | Kaip daznai ziema rodyti snaiges ir tikrinti kaupimosi vietas; leidziama 1–60 sek. |
| `weather.snow-particles-per-player` | `24` | Snaigiu daleliu kiekis vienam zaidejui per snygio tikrinima (1–100). |
| `weather.snow-accumulation-attempts-per-player` | `18` | Atsitiktiniu sniego kaupimosi vietu patikru skaicius vienam zaidejui (1–100). |
| `weather.snow-melting` | `true` | Ar ne ziema tirpdyti sniega uzkrautuose chunk'uose, isskyrus snieguotus biomus. |
| `environment.seasonal-foliage-particles` | `true` | Ar prie medziu rodyti sezonines augmenijos daleles. |
| `temperature.*-base-c` | skirtinga | Sezono aplinkos temperaturos atskaitos taskas. |
| `temperature.water-cooling-c` | `10.0` | Jaučiamos temperatūros sumažėjimas vandenyje. |
| `temperature.winter-water-extra-c` | `12.0` | Papildomas vandens šaltis žiemą. |
| `temperature.wet-duration-seconds` | `60` | Kiek sekundžių po išlipimo žaidėjas lieka šlapias. |
| `temperature.wet-cooling-c` | `4.0` | Šlapio žaidėjo jaučiamos temperatūros sumažėjimas. |
| `temperature.freeze-start-c` | `0.0` | Zemiau sios kuno temperaturos kaupiasi uzsalimas. |
| `temperature.cold-damage-c` | `-8.0` | Zemiau sios temperaturos periodiskai daroma zala. |
| `temperature.heat-damage-c` | `48.0` | Perkaitimo zalos riba. |
| `crop-growth.*` | `0.20–1.00` | Paseliu naturalaus augimo ivykiu sekmes tikimybe. |
| `seasonal-benefits.spring.bee-pollination` | `true` | Ar pavasari bites gali padidinti paseliu augimo sekmes tikimybe. |
| `seasonal-benefits.spring.bee-pollination-radius` | `8` | Atstumas blokais, kuriuo ieskoma biciu (apribotas 1–16). |
| `seasonal-benefits.spring.bee-growth-bonus` | `0.20` | Tikimybes priedas paseliui, kai netoliese yra bite; bendra tikimybe nevirsija 100 %. |
| `seasonal-benefits.summer.livestock-growth-multiplier` | `0.50` | Kokia likusios jauniklio augimo trukmes dalis paliekama vasara (0–1). |
| `seasonal-benefits.autumn.harvest-bonus-chance` | `0.25` | Tikimybe subrendusio derliaus metu gauti viena papildoma produkta (0–1). |

## Pastabos

- Pluginas tikrina nustatymu ribas: snygio intervala apriboja 1–60 sekundziu,
  daleliu ir kaupimosi bandymu skaiciu — 1–100. Sniego tirpimas apima ir seniau susidariusi sniega; saltieji
  biomai apsaugomi nuo tirpinimo.
- Pluginas tycia nekeicia pasaulio biome ar dienos trukmes, kad nepakenktu
  pasaulio generavimui ar kitoms oro sistemoms.
- Orus nustato per Bukkit pasaulio oro API, todel jie yra bendri tam pasauliui.
  Jei serveryje naudojamas kitas oro valdymo pluginas, suderinkite jo nustatymus.
- Nustatymu reiksmems `0.0–1.0` naudokite taska kaip dešimtainį skirtuką.