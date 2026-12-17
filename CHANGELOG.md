# Change Log in OS2compliance

All notable changes to the project MUST be documented in this file.

The format can be based on [Keep a Changelog](http://keepachangelog.com/)
and this project adheres to adher to [Semantic Versioning](http://semver.org/).

## [Unreleased]


## [2.10.0] - 2026-12-17
### Added
- (https://os2web.atlassian.net/browse/COMPLY-377) (Generelt) Adgangen kan nu afgrænses til ét eller flere af de ni moduler, enten via en FK-adgangsstyring-systemrolle eller pr. bruger. Navigation, lister, detaljesider, søgning og autocomplete viser kun de moduler brugeren har adgang til, og et direkte kald til et skjult modul giver 403. Administrator og Superbruger påvirkes ikke
- (https://os2web.atlassian.net/browse/COMPLY-131) API'et kan nu læse og skrive fortegnelser (inkl. databehandling og konsekvensvurdering), risikovurderinger (inkl. trusler), konsekvensanalyser (DPIA), hændelser og opgaver. Et ER-diagram over datamodellen findes under den nye menu "Udvikler" sammen med API-dokumentationen
- (https://os2web.atlassian.net/browse/COMPLY-360) (Opgaver/Aktiver) Links på opgaver og kontroller og produktlinks på aktiver kan nu få et navn. Navnet vises som linktekst med den fulde adresse ved mouseover, og links uden navn vises som før
- (https://os2web.atlassian.net/browse/COMPLY-466) API'et kan nu også håndtere kontaktpersoner, foranstaltninger, relationer, standarder med grupper og afsnit, trusselskataloger, tags, valglister, mailskabeloner og DPIA-skabelonen. Opgaver og kontroller kan udføres, foranstaltninger knyttes til trusler, risikovurderinger fravælges, TIA på aktiver accepteres og ansvar overdrages fra én bruger til en anden
- (https://os2web.atlassian.net/browse/COMPLY-482) (Opgaver) Gentagelse kan nu også sættes til "Ugentligt" og "Hvert 4. år". "Hvert 4. år" kan også vælges som revisionsinterval på risikovurderinger, dokumenter og konsekvensanalyser og som interval for tilsyn
- (https://os2web.atlassian.net/browse/COMPLY-414) (Fortegnelse) En behandlingsaktivitet kan nu kopieres fra Handlinger i oversigten. Kopien får alle felter og databehandlingen med og knyttes til de samme aktiver, leverandører og dokumenter. Konsekvensvurderingen starter tom, og risikovurderinger, konsekvensanalyser og opgaver kopieres ikke
- (https://os2web.atlassian.net/browse/COMPLY-429) (https://os2web.atlassian.net/browse/COMPLY-442) (Aktiver) Tilsynsoverblikket har tre nye kolonner, "Databehandleraftale", "DBA-dato" og "DBA-link", som kan til- og fravælges og er fravalgt som standard. Der kan sorteres og filtreres på dem, og de kommer med i Excel-udtrækket. Er databehandleraftalen sat til "Nej" eller "Ikke relevant", vises det i kolonnen "Tilsynsform"
- (https://os2web.atlassian.net/browse/COMPLY-481) (Risikovurderinger) Ledelsesrapporten (Word og PDF) for en risikovurdering af et aktiv viser nu aktivets beskrivelse og, når aktivet har en leverandør, leverandørens beskrivelse under Systeminformation. Leverandørbeskrivelsen vises uden formatering, men med afsnit og punkter som linjeskift
- (https://os2web.atlassian.net/browse/COMPLY-434) (Administration) Der kan nu indsættes billeder, fx et logo, i mailskabeloner. Billedet indlejres i selve mailen, så det vises, uden at modtageren skal hente billeder. Billedet skal være PNG, JPG eller GIF og højst 50 KB og 600 × 200 pixel
- (https://os2web.atlassian.net/browse/COMPLY-440) (Tilsyn) Tilsynsmodel-valglisten har fået værdien "NIS 2-tilsyn". Filteret "Tilsynsform" i tilsynsoverblikket rammer nu også "Yderligere tilsynsmodeller", og den nye kolonne "Seneste tilsyns form" kan til- og fravælges og filtreres på. Tilsynsopgaver fra DBS får et tag pr. kategori, "GDPR-tilsyn" eller "NIS 2-tilsyn", så de kan søges frem
- (https://os2web.atlassian.net/browse/COMPLY-413) (Trusselskataloger) Et trusselskatalog kan nu importeres fra en Excel-fil (.xlsx) eller en semikolonsepareret CSV-fil i UTF-8 med kolonnerne trusselstype og trussel, enten som et nyt katalog eller ind i et eksisterende. Før importen vises antal trusler pr. type og de rækker, der ikke kan læses og springes over, og en skabelon kan hentes i dialogen. "Gem som Excel" på et katalog henter truslerne i samme format
- (https://os2web.atlassian.net/browse/COMPLY-443) (Aktiver/Generelt) Kategori er nu en valgliste, der kan redigeres under Valglister ligesom Aktivtype. Grøn, Gul, Rød og Hvid er oprettet som værdier, så eksisterende aktiver beholder deres kategori. API'et tager fortsat imod og returnerer GREEN, YELLOW, RED og WHITE, også når værdierne er omdøbt, og andre værdier angives med deres navn
- (https://os2web.atlassian.net/browse/COMPLY-427) (Generelt) Under Indstillinger > Felter kan felter, der ikke bruges, nu skjules for alle brugere på aktiver, fortegnelser, opgaver, risikovurderinger, leverandører, dokumenter, standarder, konsekvensanalyser og foranstaltninger. Et skjult felt vises hverken ved visning eller redigering, i kolonnevælgeren, i Excel-udtrækket eller i den globale søgning. Indholdet slettes ikke, og felter der er obligatoriske, eller som løsningen regner på, kan ikke skjules
- (https://os2web.atlassian.net/browse/COMPLY-436) (Risikovurderinger) Øverst på en risikovurdering af et aktiv, en behandlingsaktivitet eller en leverandør vises nu en fane for hver risikovurdering af samme element, nyeste først og navngivet med titel og dato. Et klik på en fane viser den risikovurdering, og knappen "Handlinger" ved fanerne har Ret, Kopiér og Slet. Der vises kun faner for de risikovurderinger, man har adgang til
- (https://os2web.atlassian.net/browse/COMPLY-452) (Aktiver/Opgaver) Når et aktiv gøres inaktivt, i brugerfladen, via API'et eller af OS2kitos, får aktivets åbne opgaver og kontroller tagget "Inaktivt aktiv", og de ansvarlige får en mail med en liste over opgaverne. Mailen kan tilpasses under mailskabeloner. Gøres aktivet aktivt igen, fjernes tagget, og i relationerne står "Inaktiv" ved inaktive aktiver. Åbne opgaver på aktiver, der allerede er inaktive, får tagget ved opdateringen
- (Ad-hoc) (API) En API-nøgle kan nu gøres skrivebeskyttet med kolonnen `read_only` i `api_clients`. En skrivebeskyttet nøgle får 403 på alt andet end GET, HEAD og OPTIONS. Eksisterende nøgler kan fortsat skrive
- (Ad-hoc) (API) En API-nøgle kan angive brugeren, den handler for, i headeren `On-Behalf-Of`. Kaldet køres så som den aktive bruger med det brugernavn, så ændringer står i brugerens navn med nøglens navn i parentes i stedet for systemets; en ændring på vegne af en ukendt eller deaktiveret bruger giver 403, mens læsning kører som systemet
- (Ad-hoc) (Administration) Administratorer kan nu oprette, redigere og slette API-nøgler under Administration > Integrationer. En ny nøgle vises kun én gang, og ændringer står i handlingsloggen
- (https://os2web.atlassian.net/browse/COMPLY-464) (API/Aktiver) Et system kan nu via API'et angive, hvilke felter på et aktivs fane Generelt det vedligeholder. Felterne låses ved redigering, i dialogen fra aktivlisten og ved overdragelse af ansvar og mærkes med systemets ikon, eller et standardsymbol hvis det intet har, også ved navnet i aktivlisten. Holdes musen over mærket, står der "Vedligeholdes i <system> – rettes dér". Et andet systems forsøg på at rette dem afvises med 422, der nævner de låste felter. Et felt har kun én ejer, og på aktiver fra OS2kitos ejer OS2kitos sine felter som før. API-dokumentationen beskriver, hvordan et system markerer sine felter
- (https://os2web.atlassian.net/browse/COMPLY-464) (API) Aktiv/inaktiv, AI-anvendelse, driftsansvarlig og ansvarlige forvaltninger kan nu læses og sættes via aktiv-API'et. Udelades de ved PUT, bevares de
- (https://os2web.atlassian.net/browse/COMPLY-464) (Administration) Under Integrationer kan en administrator nu give et system et ikon, spærre dets API-nøgle og forny den. En spærret eller fornyet nøgle beholder sine låste felter, mens en slettet nøgle låser dem op
- (Ad-hoc) (API) Et aktivs tilsyn kan nu listes og registreres via `/api/v1/assets/{id}/oversights`. Et tilsyn registreret via API'et virker som i brugerfladen: aktivets næste tilsynsdato flyttes, og tilsynsopgaven logges og får ny frist

### Changed
- (Ad-hoc) (Drift) Containeren kører nu som bruger 1000 med read-only filsystem og uden capabilities. Selvhostede installationer skal sikre, at monterede filer kan læses af uid 1000, og at /tmp er skrivbar
- (https://os2web.atlassian.net/browse/COMPLY-377) (Risikovurderinger/Konsekvensanalyser) Begrænset adgang kan ikke længere oprette eller kopiere risikovurderinger og konsekvensanalyser
- (https://os2web.atlassian.net/browse/COMPLY-377) (Generelt) Læseadgang har ikke dashboardet og lander derfor på Standarder, og mister Hændelser
- (https://os2web.atlassian.net/browse/COMPLY-377) (Leverandører/Dokumenter) Bruger kan redigere og slette alle leverandører, men kan kun åbne de dokumenter, brugeren er ansvarlig for
- (https://os2web.atlassian.net/browse/COMPLY-131) PUT på et aktiv via API'et fjerner nu leverandøren, når `supplier` udelades. Tidligere blev den eksisterende leverandør beholdt
- (https://os2web.atlassian.net/browse/COMPLY-464) (API) Felterne `createdBy` og `updatedBy` i API'ets svar viser nu API-nøglens navn i stedet for "system", når kaldet er foretaget uden `On-Behalf-Of`. Det gælder alle ressourcer
- (https://os2web.atlassian.net/browse/COMPLY-464) (API) Driftsansvarlig sættes ikke længere til systemejeren, når et aktiv oprettes via API'et, men angives med `operationResponsibleUsers`
- (https://os2web.atlassian.net/browse/COMPLY-464) (API) En PUT, der ændrer et felt, OS2kitos vedligeholder på et aktiv, afvises nu med 422. Egenskaber med præfikset `kitos_` og `old_kitos_usage_uuid` kan kun sendes tilbage, som de blev læst, og giver ellers 400, også ved oprettelse. Udelades de ved PUT, bevares de
- (https://os2web.atlassian.net/browse/COMPLY-464) (API) Deaktiverede systemejere på et aktiv bevares nu, når de sendes tilbage ved PUT. Tidligere blev de fjernet
- (https://os2web.atlassian.net/browse/COMPLY-464) (Administration/API) Overdragelse af ansvar springer nu aktiver over, hvis systemejer vedligeholdes af en API-nøgle. Via API'et gælder det kun en anden nøgle end den, der overdrager. Dialogen viser, hvad der blev sprunget over, og hvilket system der vedligeholder systemejer. Aktiver fra OS2kitos overdrages som før

### Fixed
- (Ad-hoc) (Tilsyn) Et tilsyn med en konklusion på over ca. 2000 tegn kunne ikke gemmes, når aktivet havde en tilsynsopgave. Konklusionen afkortes nu i opgavens log, og hele konklusionen står på tilsynet
- (Ad-hoc) (API) Listen over aktiver tog flere sekunder at hente med mange aktiver pr. side. Brugere, leverandører, afdelinger, links og egenskaber hentes nu samlet for hele siden, og status for risikovurdering slås op uden at gennemløbe alle relationer for hvert aktiv
- (Ad-hoc) (API) Et dokument fra `/api/v2/documents` manglede `id` og `includeInYearWheel`, så det ikke kunne findes igen, og en rettelse tog det ud af årshjulet. Begge felter er nu med, `includeInYearWheel` læses fra dokumentets revisionskontrol, og udelades feltet ved PUT, beholdes værdien
- (Ad-hoc) (API) Oprettelse af et aktiv uden `supplier` og af en leverandør uden `properties` fejlede med 500. Begge felter kan nu udelades, som dokumentationen siger
- (Ad-hoc) (Dokumenter) Var et andet dokuments revisionskontrol koblet på et dokument, ændrede en redigering af dokumentet den anden kontrols frist, ansvarlige enhed og årshjul. Var koblingen til dokumentets egen kontrol fjernet, blev der oprettet en kontrol mere. Kontrollen findes nu ud fra det dokument, den er oprettet til
- (Ad-hoc) (API) PUT på et aktiv fejlede med 500, når aktivet ikke havde en tilsynsmodel, og slettede ydelse, tredjelandsoverførsel og accepteret grundlag på underleverandører, der blev sendt med igen. Begge dele er rettet
- (https://os2web.atlassian.net/browse/COMPLY-481) (Risikovurderinger) Uden leverandør viste ledelsesrapporten "Leverandør: Ukendt" i PDF og en tom række i Word. Rækken vises nu kun, når der er en leverandør
- (Ad-hoc) (Risikovurderinger) PDF-rapporten for en risikovurdering af en fortegnelse viste altid "Ikke udfyldt" ved "Brugerstyring udarbejdet" og "Loggningsprocedure udarbejdet". Værdierne hentes nu fra fortegnelsens databehandling
- (Ad-hoc) (Risikovurderinger) Ledelsesrapporten for en risikovurdering af et aktiv viste "Formål: Ikke angivet", selvom formål kun findes på fortegnelser. Rækken vises nu kun for fortegnelser, og Excel-udtrækket lader formål stå tomt for aktiver
- (Ad-hoc) (Generelt) Brugere med rettighed til egne poster kunne i nogle dialoger og handlinger se, ændre eller slette risikovurderinger, opgaver, konsekvensanalyser, dokumenter og aktiver, som de ikke var ansvarlige for, og en oprettelse kunne ramme en eksisterende post. Ansvaret tjekkes nu på den gemte post, og en oprettelse laver altid en ny
- (Ad-hoc) (Statistik/Risikovurderinger) Brugere uden fuld læseadgang kunne hente statistikdata og risikobilledet, herunder navnene på alle risikovurderinger, og statistikkens akser kunne sættes til vilkårlige felter. Begge kræver nu fuld læseadgang, akserne skal være blandt diagrammets felter, og slettede poster tælles ikke længere med
- (Ad-hoc) (Konsekvensanalyser) Ved udtræk af en konsekvensanalyse hentede serveren billeder fra de adresser, der stod i besvarelserne. Kun billeder uploadet i editoren kommer nu med i udtrækket
- (Ad-hoc) Udviklingstilstanden var slået til på installationer, der ikke selv slog den fra, og oprettede en API-nøgle, der står i kildekoden. Udviklingstilstanden er nu slået fra som standard, udviklingsnøglen er tilfældig, og den kendte nøgle slettes fra eksisterende installationer
- (Ad-hoc) (Tags) Brugere fik vist knapperne til at tilføje og fjerne tags, men fik "403 Forbudt", fordi kun superbrugere og administratorer måtte. Ansvarlige kan nu tagge deres egne elementer, og knapperne vises kun, hvor man kan redigere elementet
- (gitlab #117) (Administration) "Overfør ansvar" under Inaktive ansvarlige tog ikke tilsynsansvarlig på aktiver med, og en bruger der kun var tilsynsansvarlig, blev ikke vist som ansvarlig. Tilsynsansvar vises nu som en gruppe for sig i dialogen og kan overdrages, også via API'et
- (Ad-hoc) (Generelt) Detaljesider med relaterede poster, fx et aktiv med opgaver, blev afbrudt midt i visningen. Siderne vises nu helt igen
- (Ad-hoc) (Generelt) Navne, titler og formateret tekst gemt af én bruger kunne i visse lister, dropdowns og beskrivelser blive fortolket som HTML hos andre brugere. Navne og titler vises nu altid som tekst, og formateret tekst begrænses til almindelig formatering, links og billeder
- (Ad-hoc) (Aktiver) Skiftede et system rettighedshaver i OS2kitos, beholdt aktivet den gamle leverandør, når den var oprettet af OS2kitos-synkroniseringen. Leverandøren på OS2kitos-aktiver følger nu rettighedshaveren, og en leverandør omdøbt i OS2compliance genkendes stadig
- (Ad-hoc) (Rapporter) Rapporterne Kontaktpersoner og NSIS kunne ikke åbnes i Excel, fordi de blev gemt som .xlsx, selvom filerne er i det ældre .xls-format. De gemmes nu som .xls
- (Ad-hoc) (Aktiver) Synkroniseringen af sletninger fra OS2kitos fejlede, så aktiver hvis IT-system eller anvendelse var slettet i Kitos, forblev aktive. Sletninger findes nu ved at sammenligne med kommunens anvendelser i Kitos, og kun når synkronisering af IT-systemer er slået til
- (Ad-hoc) CI: En integrationstest kunne efterlade sin databaseforbindelse med en anden kollation, så en senere test fejlede afhængigt af rækkefølgen. Kollationen sættes nu tilbage
- (Ad-hoc) (Fortegnelse, Risikovurderinger) Fortegnelsen og listen over risikovurderinger var flere sekunder om at loade ved mange risikovurderinger. De loader nu lige så hurtigt som aktivlisten
- (Ad-hoc) (Aktiver) Aktiver, hvis kobling til OS2kitos er fjernet, fik ikke et gråt OS2kitos-logo i aktivlisten, som de får på selve aktivet. Det får de nu
- (Ad-hoc) (API) En afvist API-nøgle blev skrevet i klartekst i driftsloggen. Loggen angiver nu kun, om nøglen manglede eller var ukendt, samt sti og afsenderadresse
- (Ad-hoc) (Opgaver) "Link til dokumentation" på en udført opgave gav en fejlside, hvis linket var gemt uden https:// foran. Linket får nu https:// foran, som de øvrige links på opgaven
- (Ad-hoc) (Databehandling) En egen valgmulighed med komma i navnet, fx en forventet slettefrist, blev ikke gemt, når den blev valgt. Nye valgmuligheder får nu et id uden komma; en eksisterende skal oprettes igen
- (Ad-hoc) (Lister) HTML i et navn, fx på en opgave, en behandlingsaktivitet, et dokument eller en risikovurdering, blev afviklet som kode hos dem der åbnede listen. Navnene vises nu som tekst. Links på eksterne risikovurderinger og i hændelsesfelter af typen link får https:// foran, hvis de ikke starter med http://, https:// eller mailto:
- (Ad-hoc) (Opgaver, Aktiver, Dokumenter, Fortegnelse) Et link med et andet skema end http(s), fx javascript:, blev vist som klikbart og kunne afvikle kode ved klik. Links uden http://, https:// eller mailto: foran får nu https:// foran, også de allerede gemte
- (Ad-hoc) (API) En request-body, der ikke kunne læses, fx en ukendt værdi i et felt med faste værdier, gav 400 uden forklaring. Svaret angiver nu feltet og værdien og, ved faste værdier, hvilke der er gyldige
- (Ad-hoc) (Aktiver/API) Et tomt produktlink gav 500 ved oprettelse og rettelse af et aktiv via API'et. Tomme links springes nu over som i brugerfladen. Synkroniseringen med OS2kitos slettede og genskrev desuden ved hver kørsel produktlinks, der i Kitos står uden https:// foran, selvom de var uændrede
- (Ad-hoc) (Konsekvensanalyser) Risikoejer kunne ikke ændres under redigering af en konsekvensanalyse, fordi feltet var låst. Feltet kan nu ændres af superbrugere og administratorer
- (Ad-hoc) (Opgaver, Risikovurderinger) Linket fra en opgave til dens risikovurdering åbnede kun truslens kategori, hvis opgaven var oprettet i samme browserfane. Linket åbner nu altid kategorien og viser truslen, opgaven er oprettet fra


## [2.9.2] - 2026-11-25
### Added
- (https://os2web.atlassian.net/browse/COMPLY-480) (Risikovurderinger) Ny risikomodel "4x4 Ringsted" kan vælges under indstillinger. Matricen har fire farvetrin fra grøn til rød, fordelt efter risikoscoren

### Fixed
- (gitlab #116) (Risikovurderinger) Man kunne ikke søge i listen over trusselskataloger, når man oprettede en risikovurdering eller skiftede trusselskatalog på en eksisterende. Der kan nu søges som i de øvrige valgfelter
- (Ad-hoc) (Dokumenter) Superbrugere fik "403 Forbudt", når de gemte ændringer på et dokument, de ikke selv var ansvarlige for, selvom de kunne åbne redigeringen. Superbrugere kan nu gemme ændringer på alle dokumenter
- (Ad-hoc) (Fortegnelse) Tags kunne stå flere gange i listevisningen og Excel-udtrækket, når en behandlingsaktivitet havde flere ansvarlige, afdelinger eller forvaltninger. Hvert tag vises nu én gang, som på aktivlisten
- (Ad-hoc) (Risikovurderinger) Når en risikovurdering blev signeret, blev den markeret som signeret, men rapporten fik ingen signatur. Rapporten signeres nu


## [2.9.1] - 2026-11-10
### Added
- (https://os2web.atlassian.net/browse/COMPLY-479) (Opgaver) "Ny opgave" øverst til højre har nu det element man står på forudvalgt under Relationer, på aktiver, behandlingsaktiviteter, dokumenter, leverandører, hændelser, konsekvensanalyser og risikovurderinger

### Fixed
- (Ad-hoc) (Generelt) "Powered by CKEditor"-logoet i skrivefelterne kan ikke længere klikkes og åbner ikke CKEditors hjemmeside
- (Ad-hoc) (Aktiver) Blev fanen Tilsyn gemt uden en valgt ansvarlig, blev den første bruger på listen gemt som tilsynsansvarlig og ansvarlig for tilsynskontrollen, selvom feltet så tomt ud. Det samme skete for ansvarlig, når et tilsyn blev registreret. Et tomt felt gemmes nu som ingen ansvarlig, og registreringen kræver, at der vælges en. Tømmes feltet, fjernes den hidtidige tilsynsansvarlige også fra tilsynskontrollen
- (Ad-hoc) (Aktiver) Et aktiv fra OS2kitos uden leverandør kunne ikke gemmes, da leverandøren var påkrævet, selvom feltet er låst. Den kræves ikke længere på OS2kitos-aktiver, og den natlige synkronisering udfylder den med rettighedshaveren fra OS2kitos

## [2.9.0] - 2026-10-30
### Added
- (https://os2web.atlassian.net/browse/COMPLY-318) (Generelt) Teksten i skrivefelterne er nu sort i stedet for grå, og kontrasten er øget på knapper, statusmarkeringer og links. Brugerfladen er samtidig opdateret til en nyere version af temaet
- (https://os2web.atlassian.net/browse/COMPLY-334) Versionsnummeret vises i øverste højre hjørne ved siden af tandhjulet, med byggetidspunkt og commit-id ved mouseover
- (https://os2web.atlassian.net/browse/COMPLY-422) (Fortegnelse) Artikel 30-rapporten kan hentes som Word for en enkelt behandlingsaktivitet, både fra oversigten og fra selve behandlingsaktiviteten, og for de behandlingsaktiviteter der er filtreret frem i oversigten
- (https://os2web.atlassian.net/browse/COMPLY-430) (Fortegnelse) Fanen Formål & Lovhjemmel har fået fritekstfeltet "Øvrige lovhenvisninger" til lovhenvisninger, der ikke findes i KLE. Feltet kommer med i Artikel 30-rapporten og den globale søgning
- (https://os2web.atlassian.net/browse/COMPLY-431) (Fortegnelse/Aktiver) "Forventede slettefrister" på fanen Databehandling kan nu indeholde flere slettefrister. Eksisterende værdier bevares, og Artikel 30-rapporten viser alle valgte frister
- (https://os2web.atlassian.net/browse/COMPLY-437) (Risikovurderinger) Revideringsfrekvensen har fået de samme valg som opgaver, bl.a. månedligt, kvartalsvis og halvårligt. Revideringsdatoen foreslås ud fra den valgte frekvens, og dialogen viser hvornår næste revision falder
- (https://os2web.atlassian.net/browse/COMPLY-441) (Aktiver) Aktivets risikofane har fået knappen "Ny risikovurdering" med aktivet forudvalgt. Den vises for ansvarlig, leder og superbrugere, så systemejer og systemkoordinator kan oprette risikovurderinger for deres egne aktiver uden superbrugerrollen
- (https://os2web.atlassian.net/browse/COMPLY-445) (Aktiver) Aktiver der anvender AI har fået en AI-fane med aktørrolle, risikokategori efter AI-forordningen, krav efter risikoniveau og opfølgende spørgsmål om personoplysninger. Feltet "Vurdering af risiko ved AI-brug" under Generelt er flyttet hertil, og aktivlisten har fået kolonnen "AI risikokategori"
- (https://os2web.atlassian.net/browse/COMPLY-478) (Risikovurderinger) Ny risikomodel "4x4 Køge" kan vælges under indstillinger. Matricen har fem farvetrin fra grøn til rød, og den højeste risiko (16) vises mørkerød
- (Ad-hoc) (Risikobillede) Risikomatricen og grafen "Udvikling over tid" under Risikostyring kan filtreres på kritikalitet, samfundskritisk og afdeling, som rapporten under Rapporter. Grafen følger nu også typevalget

### Fixed
- (Ad-hoc) (Risikovurderinger) Brugere og begrænsede brugere kunne kopiere en risikovurdering via adressen, selvom kopiknappen kun vises for superbrugere og administratorer. Kopiering kræver nu superbruger
- (gitlab #103) (Opgaver/Risikovurderinger) Afdelingen blev ikke udfyldt, når man valgte en ansvarlig på opgaver og risikovurderinger. Den udfyldes nu med den ansvarliges afdeling, som på dokumenter
- (gitlab #107) (Fortegnelse/Aktiver) Artikel 30-rapporten viste uddybningen af opbevaringsperioden to gange, den ene som fed overskrift, og et løst kolon når uddybningen var tom. Den vises nu én gang under overskriften "Uddybning"
- (gitlab #113) (Opgaver) En opgave med slutdato før startdato førte til en fejlside ved oprettelse, redigering og kopiering. Fejlen vises nu i formularen
- (gitlab #114) (Standarder) Fejlbeskeden blev vist forkert, når man oprettede en gruppe med et sektionsnummer der allerede fandtes
- (Ad-hoc) (Fortegnelse) GDPR-forordningens artikel 10 (oplysninger om straffedomme og lovovertrædelser) manglede under GDPR lovhjemmel, så den ikke kunne skelnes fra databeskyttelseslovens §10 om statistiske og videnskabelige undersøgelser. Artikel 10 kan nu vælges efter artikel 9, også i Artikel 30-rapporten
- (Ad-hoc) (OS2kitos-integration) Synkroniseringen fejlede ved hver kørsel, efter at KITOS havde tilføjet en ny værdi for opsigelsesvarslets løbetid på kontrakter, så ændringer fra KITOS ikke kom med. Kitos-klienten er opdateret, og nye ukendte værdier får ikke længere synkroniseringen til at fejle
- (Ad-hoc) (Behandlingsaktiviteter) En behandlingsaktivitet kunne ikke gemmes, hvis "Hvem er ansvarlig for behandling af personoplysningerne" var over 255 tegn. Feltet er udvidet til lang tekst
- (Ad-hoc) (Databehandling) Databehandlingen på fortegnelser og aktiver kunne ikke gemmes, når linket til brugerstyring eller logningsprocedure var over 255 tegn. Felterne tillader nu samme længde som linket til sletteprocedure
- (Ad-hoc) Efter konverteringen til utf8mb4_danish_ci fejlede statusfilteret på opgaver og dashboard, siden "Inaktive ansvarlige" og backup med mysqldump med "Illegal mix of collations" på MariaDB
- (Ad-hoc) Startede en ny instans mens den forrige stadig kørte opstartens dataopsætning, kunne de begge udføre samme trin, så fx diagramkonfigurationer blev oprettet to gange og opstarten derefter fejlede. Trinene låses nu, så kun én instans udfører dem
- (Ad-hoc) Tabeller oprettet på databaseservere med utf8mb3 som standard fik utf8mb3 i stedet for utf8mb4/dansk sortering. Alle tabeller konverteres nu til utf8mb4_danish_ci, og databasens standard sættes, så nye tabeller også får det
- (Ad-hoc) (Risikovurderinger) Excel-udtrækket af en risikovurdering viste truslerne i en anden rækkefølge end skærmen og Word-udtrækket og manglede de eksisterende foranstaltninger. Rækkefølgen følger nu skærmen, og foranstaltningerne har fået deres egen kolonne
- (Ad-hoc) (Opgaver) En kontrol hvis deadline var flyttet til før startdatoen, fx via revisionsdatoen på en risikovurdering eller DPIA, kunne ikke gemmes efter redigering (400 Bad Request). Startdatoen følger nu med, og eksisterende kontroller er rettet
- (Ad-hoc) Tilsynsopgaver oprettet uden ansvarlig fik aldrig en, og et fejlet kitos-match kunne kun genforsøges ved manuelt at nulstille vandmærket for DBS-synkroniseringen. Kitos-koblingen genforsøges nu ved hver kørsel, og ansvarlig udfyldes efterfølgende på åbne tilsynsopgaver der mangler en. Ramte installationer hvor DBS-integrationen blev slået til før OS2kitos
- (OS2kitos-integration) Kontraktfelterne på et aktiv stod tomme, og et system hvis kontrakt var ophørt blev ved med at stå som aktivt. Kontraktdata hentes nu uanset om kontrakten er gyldig, og et aktiv sættes inaktivt når alle kontrakter på dets systemanvendelse er udløbet eller opsagt. En kontrakt der endnu ikke er startet, eller som er spærret af en ugyldig hovedkontrakt, inaktiverer ikke
- (Ad-hoc) (Auditlog) Ændringer på elementer med et navn over 255 tegn, eller standarder med et langt id, blev ikke skrevet i auditloggen. Auditloggens kolonner til navn og id er udvidet til de længder, elementerne selv tillader
- (Ad-hoc) (Aktiver) Sortering på kolonnerne "Ansvarlige forvaltninger" og "Driftsansvarlig" gav en fejl, og søgning i dem blev ignoreret. Begge dele virker nu, og en gemt sortering på en kolonne der ikke længere findes nulstiller listens gemte søgning og sortering i stedet for at fejle
- (Ad-hoc) Den natlige oprydning af relationer kørte på alle noder samtidig og kunne fejle. Den kører nu kun hvor scheduling er slået til
- (Ad-hoc) Oprydningen af auditloggen kørte på alle noder. Den kører nu kun hvor scheduling er slået til
- (Ad-hoc) (KLE) Alle installationer hentede KLE kl. 02:30. Tidspunktet vælges nu tilfældigt mellem 02:00 og 02:59, medmindre det er sat i konfigurationen
- (Ad-hoc) (Opgavecenter) Filtrering på status "I gang" gav ingen resultater, og Excel-eksporten fejlede når der var valgt en status i filteret. Eksporten viser nu status som tekst i stedet for true/false
- (Ad-hoc) (Årshjul) En gentagen opgave kunne vises før sin første deadline, og en kontrol udført før tid stod som overskredet i den periode, den havde lukket. Udførte perioder vises nu ud fra udførelsesloggen
- (Ad-hoc) (Opgaver) Startdatoen følger nu med, når en gentagen kontrol udføres, og der sendes ikke påmindelser før startdatoen
- (Ad-hoc) (Risikovurderinger) Et skift af risikomodel kunne genberegne risikofarverne med den gamle model
- (Ad-hoc) (Årshjul) Excel-udtrækket af årshjulet viste en gentagen kontrol som udført for altid efter første udførelse
- (Ad-hoc) (Risikovurderinger/DPIA) Revideringsdatoen fulgte først kontrollens deadline, når revideringsdialogen blev åbnet, så aktivets "næste risikovurdering" kunne udfyldes med en forældet dato. Den følger nu med, når kontrollen udføres eller redigeres, og eksisterende datoer er rettet
- (Ad-hoc) (OS2kitos-integration) Systemer hvis livscyklusfase i OS2kitos var "Ubesluttet" eller ikke angivet, blev sat inaktive. Kun "Ikke i brug" inaktiverer nu, og de berørte systemer bliver aktive igen ved den natlige fulde synkronisering
- (Ad-hoc) (Leverandører) Leverandørlisten loadede meget langsomt eller slet ikke, også ved få leverandører og aktiver
- (Ad-hoc) (Aktiver) Aktivlisten loadede meget langsomt eller slet ikke ved mange aktiver, relationer og risikovurderinger
- (Ad-hoc) (Aktiver) Kolonnen "Samfundskritisk" kunne ikke filtreres. Den har nu et Ja/Nej-filter som de øvrige ja/nej-kolonner
- (Ad-hoc) (Aktiver) Kolonnerne "Er der indgået databehandleraftale", "Anvender løsningen AI", "Systemet skal arkiveres", "Kritikalitet" og "Kategori" kunne ikke filtreres. De har nu en vælger med de mulige værdier, og filtre på en fast værdi rammer kun den værdi, så fx "Kritisk" ikke også viser "Ikke kritisk", og "Grøn" ikke også "Lysgrøn" i risikovurderingsfiltrene
- (Ad-hoc) (Dashboard) Kolonnen "Risikovurdering" under Mine Aktiver viste aktivets kritikalitet. Den viser nu farven fra seneste risikovurdering som på aktivlisten, og kan filtreres på den


## [2.8.0] - 2026-09-25
### Added
- (https://os2web.atlassian.net/browse/COMPLY-45) (Generelt) Ensartede knapper på tværs af siderne
- (https://os2web.atlassian.net/browse/COMPLY-119) (Opgavecenter) Filtrering på listevisninger med multiselect pr. status
- (https://os2web.atlassian.net/browse/COMPLY-137) (Aktiver) Nye valgfri kolonner på aktiv-oversigten
- (https://os2web.atlassian.net/browse/COMPLY-151) (Aktiver/TIA) Systemejer kan markere TIA som gennemgået og accepteret, med bemærkningsfelt
- (https://os2web.atlassian.net/browse/COMPLY-164) (Opgavecenter) Startdato på opgaver og kontroller; "Deadline" hedder nu "Slutdato" på listerne
- (https://os2web.atlassian.net/browse/COMPLY-287) (Rapporter) Højeste konsekvens vises med registreret/organisation og fortrolighed/integritet/tilgængelighed i PDF og Word
- (https://os2web.atlassian.net/browse/COMPLY-306) (Opgavecenter/Dashboard) Fra/til-datointerval på opgavelisterne, med valg af om intervallet rammer slutdato eller sidst udført
- (https://os2web.atlassian.net/browse/COMPLY-333) (Risikobillede) Filtrering på kritikalitet, samfundskritisk og afdeling
- (https://os2web.atlassian.net/browse/COMPLY-337) (Opgaver) Markering af at en opgave er i gang, med statusnote
- (https://os2web.atlassian.net/browse/COMPLY-342) (Administration) Overførsel af ansvar kan afgrænses til udvalgte elementer
- (https://os2web.atlassian.net/browse/COMPLY-343) (Risikovurdering) Antal hændelser de seneste 12 måneder vises på vurderingen
- (https://os2web.atlassian.net/browse/COMPLY-346) (Aktiver) Aktiv/inaktiv afledes af systemets status
- (https://os2web.atlassian.net/browse/COMPLY-361) (Opgavecenter) Valg mellem at blive på siden eller gå til oversigten efter udført kontrol
- (https://os2web.atlassian.net/browse/COMPLY-367) (OS2kitos-integration) Aktiv/inaktiv følger livscyklusfasen fra OS2kitos
- (https://os2web.atlassian.net/browse/COMPLY-368) (Risikovurderinger) Farvefilteret på risikolisten tilbyder kun de farver, den valgte risikomodel bruger
- (https://os2web.atlassian.net/browse/COMPLY-375) (Aktiver) Notifikation når et system oprettes eller inaktiveres automatisk. Modtager(e) og de to hændelser slås til under Indstillinger, og mailteksten rettes under Mailskabeloner. Inaktivering udløses kun af OS2kitos-synkronisering — API'et kan ikke ændre aktiv/inaktiv.
- (https://os2web.atlassian.net/browse/COMPLY-376) (Standarder) Pænere Word-eksport af informationssikkerhedshåndbogen, tydeligere klik-for-at-redigere og "Vis HTML" i editoren
- (https://os2web.atlassian.net/browse/COMPLY-381) (Leverandører) Land som valgfri kolonne
- (https://os2web.atlassian.net/browse/COMPLY-382) (Leverandører) Aktiver vises også for underleverandører, med rolle og antal pr. rolle
- (https://os2web.atlassian.net/browse/COMPLY-384) (Hændelser) Gem som kladde uden at obligatoriske felter er udfyldt
- (https://os2web.atlassian.net/browse/COMPLY-385) (Administration) Handlingslog med hvem der har ændret hvad hvornår, inkl. før/efter-visning
- (https://os2web.atlassian.net/browse/COMPLY-387) (Konsekvensanalyser) DPIA kan hentes som Word-dokument
- (https://os2web.atlassian.net/browse/COMPLY-391) (Risikovurdering) Ny type "Leverandør"
- (https://os2web.atlassian.net/browse/COMPLY-409) (Risikovurderinger) Foranstaltninger vises med navn og link; beskrivelsen styres af en indstilling, og de to rækker er omdøbt til "Eksisterende foranstaltninger" og "Supplerende bemærkninger"
- (https://os2web.atlassian.net/browse/COMPLY-412) (Trusselskataloger) Filtrering på skjulte og synlige kataloger
- (https://os2web.atlassian.net/browse/COMPLY-415) (Risikobillede) Ny risikomatrix
- (https://os2web.atlassian.net/browse/COMPLY-418) (Dokumenter/Opgaver) Afdeling og forvaltning på dokumentet, og afdeling, forvaltning og link overføres til revisionskontrollen
- (https://os2web.atlassian.net/browse/COMPLY-446) (Risikostyring) Konsekvensanalyser uden aktiv
- (https://os2web.atlassian.net/browse/COMPLY-447) (Dashboard) Aktiver vises også for driftsansvarlige
- (Ad-hoc) Hændelsesoverblikket kan filtreres pr. kolonne og på valgt datofelt
- (Ad-hoc) Til test: e2e-drejebog med isoleret miljø og rapportgenerator

### Changed
- (Fortegnelser) KL's mappede behandlingsaktiviteter opdateret til version 1.8 af arket (95 pakker, ny aktivitet F, hjemmel rettet fra databeskyttelseslovens §10 til §8 på 56 aktiviteter) og den bundtede KLE-emneplan fornyet til 2026-05-01. **Kun nye tilslutninger får indholdet** — eksisterende installationer beholder deres nuværende fortegnelser, indtil `importRegister` kan matche på andet end titlen.
- (Ad-hoc) Fjernet Role-entiteten, som var dødt kode fra NIBIS

### Fixed
- (https://os2web.atlassian.net/browse/COMPLY-432) (Opgaver) Gentagne kontroller inden for samme periode skubbede deadline flere intervaller frem. Næste deadline beregnes nu ud fra udførelsesdatoen og kan rettes i udfør-dialogen
- (gitlab #57) Tilsyn blev registreret på forkert opgave når et aktiv havde flere linkede tilsynsopgaver
- (gitlab #58) Kopiering af risikovurdering medtog ikke kommentarfeltet
- (gitlab #59) Global søgning viste slettede aktiver og førte til "siden blev ikke fundet"
- (gitlab #61) Forkert antal aktiver i leverandøroversigten
- (gitlab #64) OS2kitos-synkronisering markerede aktiver som ændrede selvom intet var ændret
- (gitlab #68) "Ikke relevant" på risikovurdering havde intet synligt klikmål
- (gitlab #70) Oprettelse af aktiv via API'et fejlede
- (gitlab #71) Aktiv blev oprettet med tilfældig leverandør når leverandørfeltet stod tomt
- (gitlab #72) Delte id'er i relatable-hierarkiet opdages nu af et natligt tjek
- (gitlab #82) Fejl i søjlediagrammet for hændelsesstatistik
- (gitlab #83) Supplerende bemærkninger på risikovurderinger kunne ikke findes i den globale søgning
- (gitlab #84) Risikoskemaet slog den samme indstilling op én gang pr. trussel
- (gitlab #86) Nyt trusselskatalog blev oprettet som skjult og forsvandt fra listen
- (gitlab #88) DBS-tilsynssiden hentede et javascript der ikke fandtes, og Excel-udtrækket fejlede
- (gitlab #89) En behandlingsaktivitets titel kunne kun ses afkortet i brødkrummen
- (gitlab #90) 403-siden kastede en TypeError i browserkonsollen
- (gitlab #92) "Signatar" på aktivets DPIA-fane hedder nu "Underskriver"
- (gitlab #93) Databehandleraftale blev sat til "nej" ved oprettelse i stedet for at stå blank
- (Standarder) Nye krav fik numre med huller (fx 1.5, 1.10, 1.11), fordi kravets viste nummer blev udledt af en primærnøgle der deles på tværs af alle standarder
- (Standarder) Kravets nummer blev ikke opdateret i relationer, opgaver, rapporter og global søgning når rækkefølgen blev ændret med træk og slip
- (Standarder) Omsortering var ikke afgrænset til den standard kaldet angav
- (OS2kitos-integration) Al skrivning til OS2kitos med en dato blev afvist. Datoer blev sendt som epoch-tal i stedet for som tekst, og OS2kitos afviste hele opdateringen — ikke kun datofeltet. Det ramte synkronisering af risikovurdering og DPIA samt forretningskritisk/arkiveringspligt, og fejlede fra opdateringen af Kitos-klienten d. 2. juli 2026. Rettet i kitos-client release-1.3.3
- (OS2kitos-integration) "Synkroniser til OS2kitos" på risikovurderingen fejlede lydløst ved manuel udfyldning, fordi et tomt dokumentationslink blev sendt med og afvist af OS2kitos
- (OS2kitos-integration) DPIA-linket blev skrevet i risikovurderingens dokumentationsfelt i OS2kitos og overskrev dermed linket til risikovurderingen
- (Fortegnelser) Udrulningen af version 1.8 på eksisterende installationer trukket tilbage. Den oprettede dubletter i stedet for at opdatere og overskrev kommunens egne rettelser af hjemmel og KLE. Én kommune nåede at få den og er genoprettet fra backup.
- (Opgavecenter/Årshjul) Gentagne opgaver vises ikke længere i årene før deres første deadline. En årlig opgave med første deadline 12/08-2027 dukkede op som overskredet d. 12/08-2026, fordi årshjulet regnede baglæns fra næste deadline helt tilbage til opgavens oprettelsesdato. Baglæns fremskrivning stopper nu ved den ældste deadline, opgaven har haft.
- (Opgavecenter/Årshjul) En enkelt opgave uden deadline fik hele årshjulet til at fejle. Den springes nu over.
- (Ad-hoc) Hændelser blev oprettet i dublet ved gentagne indsendelser af samme formular
- (Ad-hoc) Der blev ikke oprettet tilsynsopgave når DBS genudgav en kendt audit
- (Ad-hoc) Den delte id-generator skrives nu ud, så HHH000398 forsvinder fra opstartsloggen
- (Ad-hoc) CI: fastsat docker-API-version så Testcontainers kan tale med Docker 29


## [2.7.0] - 2026-06-14
### Added
- (https://os2web.atlassian.net/browse/COMPLY-41) (Aktiver/Generelt) Visning af resultatet for senest gennemførte kontroller, deadline og opgavetype
- (https://os2web.atlassian.net/browse/COMPLY-57) (Aktiver/generelt) Markering af integrationer mellem systemer
- (https://os2web.atlassian.net/browse/COMPLY-149) (Aktiver/TIA) Mulighed for at notere at der ikke skal udarbejdes en TIA
- (https://os2web.atlassian.net/browse/COMPLY-150) (Aktiver/TIA) Mulighed for at indsætte link til TIA
- (https://os2web.atlassian.net/browse/COMPLY-292) (Aktiver/DPIA) Ved oprettelse af en påmindelse om at genbesøge DPIA skal det være systemansvarlig i stedet for systemejer, der default står som ansvarlig på opgaven
- (https://os2web.atlassian.net/browse/COMPLY-324) (Opgavecenter/Ny fane) Dynamisk og brugerrettet årshjul
- (https://os2web.atlassian.net/browse/COMPLY-350) (Opgavecenter) Kolonne der viser tilknyttet risikovurdering
- (https://os2web.atlassian.net/browse/COMPLY-408) DBS-integration v2: migrering til DBS' nye API — ny API-klient (dbs-platform-client) og samlet synkronisering, letvægts cutover via kitos_uuid der bevarer aktiv-relationer, backfill-konfiguration pr. kommune + driftsdokumentation samt pilottest på Rebild Kommune + enhedstests
- (https://os2web.atlassian.net/browse/COMPLY-344) (Opgaver) Arbejdsgang for registrering af tilsyn og udførelse af den tilhørende opgave
- (https://os2web.atlassian.net/browse/COMPLY-336) (DBS tilsyn) Mulighed for at definere hvem der er ansvarlig
- (https://os2web.atlassian.net/browse/COMPLY-338) (DBS tilsyn) Aktiver uden tilsyn markeres med "ingen dba"
- (https://os2web.atlassian.net/browse/COMPLY-392) (Aktiver/DBS tilsyn) Navneændring fra "DBS tilsyn" til "Tilsyn"
- (https://os2web.atlassian.net/browse/COMPLY-263) (Aktiver/Generelt) Mulighed for at vælge flere tilsynsmodeller
- (https://os2web.atlassian.net/browse/COMPLY-121) (Aktiver/DBS tilsyn) Ved oprettelse af tilsyn via leverandøren foreslås tilknyttede systemer

### Fixed
- (gitlab #1) Fejl i antal løsninger
- (gitlab #2) Forkert terminologi
- (gitlab #3) Manglende download af DPIA
- (gitlab #13) Kan ikke fjerne lovhenvisninger fra "Relevante lovhenvisninger" på Fortegnelse
- (gitlab #14) Dialog for oprettelse af ny opgave lukker og mister data ved klik udenfor
- (gitlab #15) Notifikation om kommende deadline sendes selvom kontrol er udført
- (gitlab #18) NullPointerException i task-grid når task har NULL task_type eller repetition
- (gitlab #19) Datofelt på databehandleraftale fejler ved manuel indtastning uden ledende nul
- (gitlab #20) Kopiering af risikovurdering medtager ikke tilknyttede foranstaltninger
- (gitlab #21) Systemroller (Driftsansvarlig/Systemansvarlig) vises forkert i risikorapport (PDF/DOCX/Excel)
- (gitlab #22) Standard-ID med skråstreger ødelagde URL og gjorde standarden utilgængelig (input-validering på ID ved oprettelse + robust håndtering af 404 på progress-endpoint)
- (gitlab #23) Man kan ikke redigere/slette eksisterende foranstaltninger
- (gitlab #35) StandardController eksponerede entitet i stedet for DTO mod frontend
- (gitlab !469) Owner-brugere kunne ikke administrere trusler (tilføj/ret/slet samt vælg trusselskataloger) på egne risikovurderinger — frontend var gated til *_all-roller, mens backend tillod *_owner
- (gitlab !473) Død Rediger-knap på aktivets Sikkerhedsfane ved tilpasset sikkerhedsskema (JS-fejl når et betinget opfølgningsspørgsmål var fjernet fra kommunens skema)
- (gitlab !464) Signeringslink forblev aktivt efter sletning af en risikovurdering — en slettet/tilbagetrukket vurdering (eller DPIA) kunne stadig signeres og PDF'en blev signeret og uploadet pga. manglende else-gren i SigningController; viser nu en "trukket tilbage"-side
- (gitlab !476) Dublerede StandardSections når krav oprettes fik /standards til at crashe ("More than one row with the given identifier was found") — createSection kunne overskrive en eksisterende template-sektion ved identifier-kollision; udleder nu @Id, sektion, navn og sortKey af én værdi, bumper til næste ledige nummer ved kollision og tilføjer UNIQUE-constraint på standard_sections.template_section_identifier (V1_113)
- (Ad-hoc) Manglende redigeringsmulighed i standarder
- (Ad-hoc) Risikovurderinger var ikke synlige for systemejere, systemansvarlige og signeringsansvarlige på tilknyttede aktiver (jf. rollebeskrivelsen "Roller i OS2compliance") — rammer fx systemansvarlige der ikke selv er risikoejer. Konsekvensanalyser var omvendt synlige for alle almindelige brugere og begrænses nu tilsvarende til egne
- (Ad-hoc) Man kan oprette en konsekvensanalyse uden værdier
- (Ad-hoc) JS-fejl i fortegnelse view
- (Ad-hoc) Forskellig styling på card bodies på fortegnelser og aktiver
- (Ad-hoc) Duplikerede tags vist på aktiv-oversigt
- (Ad-hoc) Samlet rettelse af notifikationslogik (notify-fix)
- (Ad-hoc) Sanitering af filnavne på downloads (header-parsing)
- (Ad-hoc) Diverse bugfixes i trusselsvurderings-rapport
- (Ad-hoc) CI: anvend seneste version af review-workflow

## [2.6.0] - 2026-03-24
### Added
- (Ad-hoc) Ændringer til aktiv-fanen Foranstaltninger
- (Ad-hoc) Tilføj link til manual
- (Ad-hoc) Til drift og fejlsøgning: Task der sørger efter duplikedere id'er i relatebar tabeller
- (Gentofte 2.1) Udregnede felter på aktiver og behandlingsaktiver
- (Gentofte 2.2) Udvidelse af ”Gem som Excel”
- (Gentofte 2.3) Udvidelser til aktiver og behandlingsaktiviteternes listevisning
- (https://os2web.atlassian.net/browse/COMPLY-249) (Risikostyring/Forside) Administrator skal kunne ændre "udgangspunkt" for en risikovurdering eksempelvis fra scenarie til it-system
- (https://os2web.atlassian.net/browse/COMPLY-297) (Aktiver/DBS Tilsyn) Under opgaver skal skal også være link til systemforsiden
- (https://os2web.atlassian.net/browse/COMPLY-307) Flere ting står på engelsk og ikke dansk
- (https://os2web.atlassian.net/browse/COMPLY-294) (Aktiver/Generelt) På listen over hændelser skal dato for oprettelsen vises
- (https://os2web.atlassian.net/browse/COMPLY-340) (Trusselskatalog) mulighed for at skifte linje i beskrivelsesfeltet

### Fixed
- (Ad-hoc) Sorteringsfejl i standarder
- (Ad-hoc) Fejl i statistikvisningen for hændelser
- (Ad-hoc) Kan ikke vælge databehandleraftale dato
- (Ad-hoc) Behandlingsaktiviteter -> KLE valg, broken
- (Ad-hoc) Fixed print report error 500
- (Ad-hoc) Adgang til redigering af Risikovurdering - Man kan åbne en risikovurdering, selvom man ikke har lov til det.
- (Ad-hoc) Gør fortegnelses dropdown mere læsbar
- (Ad-hoc) <br> tags i risiko pdf
- (Ad-hoc) DPIA Pdf, rettet fejl, hvor tabellen løber over, når et link er for langt til at passe ind i cellen
- (Ad-hoc) Risikovurdering dropdowns virker ikke i firefox
- (Ad-hoc) Konsekvensanalyse, fejl i revisionsinterval (javascript)
- (Ad-hoc) Fejl i overfør ansvar
- (Ad-hoc) OS2kitos ikoner mangler
- (Ad-hoc) Dokumenter med uden tags skaber en fejl
- (Ad-hoc) Dokumenter, fejl i inkluder i årshjul
- (Ad-hoc) Statistik, fejl i farver
- (Ad-hoc) Truslerne mangler når man henter en Excel rapport for en risikovurdering
- (Ad-hoc) Lange titler på risikovurderinger ødelægger knapper
- (Ad-hoc) Signerings fejlbesked
- (Ad-hoc) Mærkelige kolonnestørrelser på risikovurderinger
- (Ad-hoc) Fejl i behandlingsaktivitet overskrift

## [2.5.0] - 2025-11-14
### Added
- (https://os2web.atlassian.net/browse/COMPLY-43) (Opgavecenter/Opgave og Kontrol) Ved ny opgave skal det være muligt at klikke Gem og gå til opgave eller gem
- (https://os2web.atlassian.net/browse/COMPLY-58) (Opgavecenter/Opgave og Kontrol) Oplysningerne omkring et tilsyn skal kunne udfyldes fra opgaven
- (https://os2web.atlassian.net/browse/COMPLY-84) (Rapporter) Mulighed for at udtrække liste over kontaktpersoner på leverandør
- (https://os2web.atlassian.net/browse/COMPLY-110) (Opgavecenter/Opgave og Kontrol) Mouse over ved oprettelse af opgave
- (https://os2web.atlassian.net/browse/COMPLY-141) (Aktiver og Leverandør) Slettes et aktiv der kun har én leverandør skal leverandøren automatisk slettes
- (https://os2web.atlassian.net/browse/COMPLY-146) (Aktiver/Tilsyn) Ændring af tekst
- (https://os2web.atlassian.net/browse/COMPLY-173) (Administrativt) Det skal være muligt at kunne justere alle lister selv
- (https://os2web.atlassian.net/browse/COMPLY-177) (Risikovurdering/Forside) Mulighed for at skjule risikovurderinger fra overblikket
- (https://os2web.atlassian.net/browse/COMPLY-178) (Risikostyring/Forside) Kolonne på forsiden der viser antal løste opgaver
- (https://os2web.atlassian.net/browse/COMPLY-187) (Aktiver) Man skal kunne fravælge/inaktivere muligheden for at oprette systemer i OS2compliance (ved synk fra KITOS)
- (https://os2web.atlassian.net/browse/COMPLY-189) (Dokumenter) Revidering og årshjul
- (https://os2web.atlassian.net/browse/COMPLY-203) (Opgavecenter/Opgave) Man skal kunne knytte flere ansvarlige til en opgave
- (https://os2web.atlassian.net/browse/COMPLY-216) (Leverandører) KITOS logo
- (https://os2web.atlassian.net/browse/COMPLY-218) (Risikostyring/Den enkelte risikovurdering) Udskriv i Excel
- (https://os2web.atlassian.net/browse/COMPLY-225) (Opgavecenter/Opgave og Kontrol) Mulighed for tjekliste
- (https://os2web.atlassian.net/browse/COMPLY-226) (Opgavecenter/Opgave og Kontrol) Tags skal være i forskellige farver
- (https://os2web.atlassian.net/browse/COMPLY-237) (Risikostyring/Den enkelte risikovurdering) Udvid/luk alle trusler
- (https://os2web.atlassian.net/browse/COMPLY-242) (Risikostyring/Risikovurderingsrapport) Tilføjelser til risikovurderingsrapporten
- (https://os2web.atlassian.net/browse/COMPLY-250) (Risikovurdering/Den enkelte risikovurdering) Mulighed for at rette i en tilføjet trussel
- (https://os2web.atlassian.net/browse/COMPLY-266) (Opgavecenter/Opgave) Ved Kontrol status ”Ingen fejl” kræves der alligevel en kommentar
- (https://os2web.atlassian.net/browse/COMPLY-267) (Aktiver og leverandør/Tilsyn) Mulighed for at slette en leverandør fra et aktiv
- (https://os2web.atlassian.net/browse/COMPLY-269) (Aktiver/Tilsyn og databehandling) Flyt felter om databehandleraftaler fra fanen Tilsyn
- (https://os2web.atlassian.net/browse/COMPLY-279) (Rapporter/Årshjul) Rapport over årshjul (i praksis var det bare status der manglede for rapporten)
- (https://os2web.atlassian.net/browse/COMPLY-281) (Opgavecenter/Forside) Ved "kopier opgave" skal der kunne vinges af i "Skal indgå i årshjul".
- (https://os2web.atlassian.net/browse/COMPLY-284) (Risikostyring/Den enkelte risikovurdering) CC felt ved afsendelse
- (https://os2web.atlassian.net/browse/COMPLY-285) (Risikostyring/Risikovurderinger) Risikokataloger skal stå i alfabetisk rækkefølge
- (https://os2web.atlassian.net/browse/COMPLY-286) (Risikostyring/Risikovurderinger) Signeringsknappen (både for risikovurdering og DPIA) skal være i bunden af dokumentet
- (https://os2web.atlassian.net/browse/COMPLY-288) (Risikostyring/Rapporten) Ikke relevante trusler med i rapporten
- (https://os2web.atlassian.net/browse/COMPLY-296) (Aktiver/DBS Tilsyn) Ændring af ordlyd
- (https://os2web.atlassian.net/browse/COMPLY-298) (Leverandører) 3. landes overblik
- (https://os2web.atlassian.net/browse/COMPLY-299) (Leverandører+aktiver/oversigt) Overblik og tilsyn
- (https://os2web.atlassian.net/browse/COMPLY-301) (Dashboard) Mulighed for at se brugerrolle
- (https://os2web.atlassian.net/browse/COMPLY-305) (Hændelser) Felt til klikbar links
- (https://os2web.atlassian.net/browse/COMPLY-308) (Hændelser/Hændelseslog) Mulighed for at kunne tagge til fx risikovurdering, konsekvensanalyser, behandlingsaktiviteter, dokumenter.
- (https://os2web.atlassian.net/browse/COMPLY-309) (Dokumenter/Nyt Dokument) Flere dokumenttyper
- (https://os2web.atlassian.net/browse/COMPLY-310) (Opgavecenter/Opgave og kontrol) Dato for udført kontrol
- (https://os2web.atlassian.net/browse/COMPLY-311) (Opgavecenter/Opgave og Kontrol) Beskrivelse af udførte kontroller
- (https://os2web.atlassian.net/browse/COMPLY-312) (Opgavecenter/Opgave og Kontrol) Individuel opsætning af påmindelse omkring opgaver
- (https://os2web.atlassian.net/browse/COMPLY-314) (Administrativt) Tags - Mulighed for at ændre/rette navn på tag efter oprettelse
- (https://os2web.atlassian.net/browse/COMPLY-315) (Administrativt) Ændring af modul-navn
- (https://os2web.atlassian.net/browse/COMPLY-329) (Aktiver/Databehandling) Nyt felt til logning
- (https://os2web.atlassian.net/browse/COMPLY-330) (Aktiver/Databehandling) Nyt felt til brugerstyring
- (https://os2web.atlassian.net/browse/COMPLY-341) Mulighed for massekontrol
- (https://os2web.atlassian.net/browse/COMPLY-242) (Risikostyring/Risikovurderingsrapport) Tilføjelser til risikovurderingsrapporten
- (https://os2web.atlassian.net/browse/COMPLY-351) (Risikostyring/Trusselsbillede) Navnet "Trusselsbillede" skal ændres til "Risikobillede"
- (https://os2web.atlassian.net/browse/COMPLY-352) (Standarder) Når man opretter et krav skal tallet i gruppenavnet være med ved ”tilhører til”
- (https://os2web.atlassian.net/browse/COMPLY-353) (Standarder) Når man opretter et krav står der ”tilhører til” det skal hedde ”tilhører” eller ”gruppe”
- (https://os2web.atlassian.net/browse/COMPLY-354) (Behandlingsaktiviteter/generelt) Statusfeltet skal man selv kunne definere under valglister
- (https://os2web.atlassian.net/browse/COMPLY-355) (Aktiver) Mulighed for selv at redigere valgliste
- (https://os2web.atlassian.net/browse/COMPLY-356) (Behandlingsaktivitet/Databehandling) Udfor notefeltet lige under Typer af personoplysninger skrives "Note"
- (https://os2web.atlassian.net/browse/COMPLY-357) (Standard) Udskriv SoA

### Changed
- (https://os2web.atlassian.net/browse/COMPLY-351) (Risikostyring/Trusselsbillede) Navnet "Trusselsbillede" skal ændres til "Risikobillede"
- (https://os2web.atlassian.net/browse/COMPLY-353) (Standarder) Når man opretter et krav står der ”tilhører til” det skal hedde ”tilhører” eller ”gruppe”

### Fixed
- (Ad-hoc) Fjern ikke OS2kitos oplysninger fra aktiv når der gemmes
- (Ad-hoc) Behandlingsansvarlige forsvandt når behandlingsrelation blev gemt, hvor man ikke selv stod som behandlingsansvarlig
- (Ad-hoc) Statistik overskredne opgaver virkede ikke
- (Ad-hoc) Tilføjet validering af trusselstype input felt, så der ikke sker server fejl, når man skriver for meget tekst 
- (Ad-hoc) Brug residual risiko i risk matrixen på dashboard
- (Ad-hoc) Fix risikovurderingsrapport kunne ikke dannes, hvis der var brug & tegn i kommentaren.

## [2.4.0] - 2025-09-10
### Added
- (https://os2web.atlassian.net/browse/COMPLY-253) (Risikostyring/Forside) Mulighed for at lave et udtræk af listen med alle risikovurderinger.
- (https://os2web.atlassian.net/browse/COMPLY-100) Global søgning
- (https://os2web.atlassian.net/browse/COMPLY-136) Tilføjelse af felter til ansvarlig forvaltning
- (https://os2web.atlassian.net/browse/COMPLY-224) Man skal kunne sætte flere links ind på en opgave
- (https://os2web.atlassian.net/browse/COMPLY-331) (Aktiver) Systemansvarlig som kolonne på listevisningen
- (https://os2web.atlassian.net/browse/COMPLY-277) Visningen i opgavehistorikken skal vende om, så den seneste kontrol står øverst
- (https://os2web.atlassian.net/browse/COMPLY-165) Opgavecenter - Mulighed for at tilføje forvaltning
- (https://os2web.atlassian.net/browse/COMPLY-69) Standarder - Oversigt over progression
- (https://os2web.atlassian.net/browse/COMPLY-252) (Administrativt) Mulighed for at konfigurere/indstille roller -> Denne er blevet til 2 nye roller begrænset og læse adgang. 
- (https://os2web.atlassian.net/browse/COMPLY-295) (COMPLY-295) Mulighed for at koble tilsyn på flere aktiver
- (https://os2web.atlassian.net/browse/COMPLY-323) Statistik modul, samling af forskellige ønsker, COMPLY-323 er den primære.
- (Ad-hoc) Mulighed for at udskrive standarder
- (Ad-hoc) Advarsel når man går væk fra en side man er ved at redigere

### Fixed
- (Adhoc) Tilføj dokument til aktiv virker ikke
- (Adhoc) Rettet OS2kitos integration, den fjernede ikke ansvarlige, den tilføjede kun
- (Adhoc) Print kontrol virkede ikke 

### Changed
- (Adhoc) Added more KLE details after test feedback 
- (Adhoc) Split excel export functionality into own endpoints

### Removed
- (Adhoc) Fjernet DPO for behandlingsaktiviteter, da der allerede var en global indstilling

## [2.3.0] - 2025-08-23

### Added
- (Løsningsbeskrivelse 15.04.2025) Fortegnelsesmodulet
- (Løsningsbeskrivelse 21.04.2025) KLE-integration
- (Løsningsbeksrivelse 16.04.2025) Udvidelse af OS2kitos integration
- (https://os2web.atlassian.net/browse/COMPLY-65) Standarder: Ændring af nuværende forside
- (https://os2web.atlassian.net/browse/COMPLY-124) (Rapporter) Samlet rapport til systemejer vedr. alle systemer
- (https://os2web.atlassian.net/browse/COMPLY-320) (Risikostyring) OS2Compliance skal understøtte NIS2 risikovurderinger
- (https://os2web.atlassian.net/browse/COMPLY-283) (Risikostyring/Den enkelte risikovurdering) Fritekstfelt
- (https://os2web.atlassian.net/browse/COMPLY-182) (Risikostyring/Opsætning) Mulighed for at ændre konsekvenstyper
- (https://os2web.atlassian.net/browse/COMPLY-282) (Risikostyring/Forside) Risikovurderingens tilknytning til systemer/behandlingsaktiviteter
- (https://os2web.atlassian.net/browse/COMPLY-260) (Aktiver/Generelt) Løsninger der imødekommer AI-forordningen
- (https://os2web.atlassian.net/browse/COMPLY-321) (Risikostyring) Risikostyring med visuel risikomatrix
- (https://os2web.atlassian.net/browse/COMPLY-101) (Administrativt) Overblik over hvilke mails systemet har sendt
- (https://os2web.atlassian.net/browse/COMPLY-66)  (Standarder/Understøttende standarder) Oprettelse af ny standard
- (https://os2web.atlassian.net/browse/COMPLY-262) (Aktiver/Generelt) Nyt felt på aktivets forside så der er 4 forskellige roller.
- (https://os2web.atlassian.net/browse/COMPLY-289) (Risikostyring/Risikovurderinger) Mulighed for at vælge flere trusselskataloger
- (https://os2web.atlassian.net/browse/COMPLY-255) (Rapporter/overblikssiderne) Mulighed for at eksportere alle sider med visninger til Excel
- (https://os2web.atlassian.net/browse/COMPLY-176) (Aktiver/oversigt) Markering på aktiver, der ikke længere er markeret som anvendt i KITOS
- (https://os2web.atlassian.net/browse/COMPLY-325) (Aktiver/Generelt) Visualisering af sammenhæng mellem systemer
- (https://os2web.atlassian.net/browse/COMPLY-188) (Opgavecenter/Opgave og Kontrol) Udvidelse af beskrivelsesfeltet i en opgave, så det automatisk passer til tekstens længde

### Fixed
- (Ad-hoc) Riskovurdering: når man fjerner indhold forsvinder scoren ikke
- (Ad-hoc) Tekstfelt i konsekvensanalyserne (DPIA)
- (Ad-hoc) Konsekvensvurdering kolonne bredder
- (Ad-hoc) Bug i "Tilknyt ekstern risikovurdering" Aktiv-fane
- (Ad-hoc) Bug - Navigation forsvinder - implementeret burger menu
- (Ad-hoc) Søgning og sortering efter navn i konsekvensanalyser virkede ikke
- (Ad-hoc) Sæt max længde på tilsyns konklusion op, og tilføje validering
- (Ad-hoc) Gør det muligt at slette dokumenter, som er anvendt som dokumentation for opgave udførsel

## [2.2.1]
### Fixed
- (Ad-hoc) Der var en fejl på konsekvensvurderingsoverblikssiden, der fjorde at den ikke kunne vises korrekt, det er retttet.

## [2.2.0]

### Added
- (Ad-hoc) Mulighed for at vælge flere E-mail påmindelser
- (Ad-hoc) De enkelte kontroller medtages i årshjulet
- (Ad-hoc) Nyt kategoriseringsfelt på aktiver
- (Ad-hoc) Tilføj mulighed for at trække excel rapport over hændelser
- (Ad-hoc) Kolonne søgning tilføjet
- (Ad-hoc) Ny administrativ side, hvor det er muligt at tilføje aktive system-typer.
- (Syddjurs/Norddjurs) Ændringer til konsekvensvurderingsrapporten - Der tilføjes en liste af risikovurdering i rapporten
- (Syddjurs/Norddjurs) Mulighed for indsættelse af billeder - Det skal være muligt at indsætte billeder i besvarelserne i konsekvensanalysen.
- (Syddjurs/Norddjurs) Tilføjelser til risikovurderingsrapporten
- (Syddjurs/Norddjurs) Konsekvensanalysen: Ændring i linkede felter
- (Syddjurs/Norddjurs) Tilføjelse af eksterne risikovurdering
- (Syddjurs/Norddjurs) Ændring af eksisterende DPIA
- (Syddjurs/Norddjurs) Tilretning af aktiver -> DPIA-fanen
- (Syddjurs/Norddjurs) Ny konsekvensanalyse detalje side
- (Syddjurs/Norddjurs) Foranstaltninger genvej flyttes
- (Syddjurs/Norddjurs) Konsekvensanalyse genvej flyttes
- (Syddjurs/Norddjurs) Nyt konsekvensanalyser modul
- (Syddjurs/Norddjurs) Ændringer til konsekvensvurderingsrapporten

### Fixed
- (Ad-hoc) Årshjulet tog alle opgaver i stedet for kun dem der var markeret til at blive inkluderet.
- (Ad-hoc) Rediger trusselskatalog knappen virkede ikke
- (Ad-hoc) Fjernelse af revisionsdato fra et dokument gav fejl
- (Ad-hoc) Ikke muligt at slette risikovurderinger med " i navnet
- (Ad-hoc) Ikke muligt at oprette tilsyn, hvis ansvarlig ikke er sat
- (https://github.com/OS2compliance/OS2compliance/issues/191) Overfør inaktive rettigheder virkede ikke 
- (https://github.com/OS2compliance/OS2compliance/issues/193) Hændelser - Manglende visning af svar ved Valgliste eller Valgliste (flere svar) (Syddjurs)
- (https://github.com/OS2compliance/OS2compliance/issues/195) Sortering på Ubehandlet tilsyn virker ikke
- (https://github.com/OS2compliance/OS2compliance/issues/196) DBS aktive vises flere gange
- (https://github.com/OS2compliance/OS2compliance/issues/197) Bruger kan ikke lave tilknytninger

## [2.1.0] - 2024-11-22
### Added
- (https://os2web.atlassian.net/browse/COMPLY-172) (Generelt) Links skal være klikbare.
- (https://os2web.atlassian.net/browse/COMPLY-79)  (Aktiver/DPIA) Felt til DPO’s kommentarer.
- (https://os2web.atlassian.net/browse/COMPLY-184) (Generelt) Ny brugerrolle med adgang til dashboard og ansvarlige opgaver. Skal kunne løse egne opgaver.
- (Ad-hoc) Syddjurs: Flere tags kan udskrives på én gang.

## [2.0.0] - 2024-10-31

### Fixed
- (https://github.com/OS2compliance/OS2compliance/issues/187) Notifikations mail loop

### Added
- (https://os2web.atlassian.net/browse/COMPLY-68)  (Standarder) Når man klikker gem, så ryger man til toppen - det vil være skønt (og tidsbesparende) hvis man bliver udfor den man netop har redigeret
- (https://os2web.atlassian.net/browse/COMPLY-80)  Modul hvor brugerne kan registrere sikkerhedsbrud
- (https://os2web.atlassian.net/browse/COMPLY-122) Mulighed for at vælge hvilke kolonner man vil have vist på forsiderne
- (https://os2web.atlassian.net/browse/COMPLY-143) Integration med DBS
- (https://os2web.atlassian.net/browse/COMPLY-200) 7) Ny DPIA skabelon (Syddjurs)


## [1.2.0] - 2024-09-10

### Fixed
- (https://github.com/OS2compliance/OS2compliance/issues/126) Manglende validering af at et aktiv er valgt
- (https://github.com/OS2compliance/OS2compliance/issues/125) Status fjernet fra fravalgte sektioner i iso2700X
- (https://github.com/OS2compliance/OS2compliance/issues/97)  Sortering på kolonner med rød/gul/grøn
- (https://github.com/OS2compliance/OS2compliance/issues/135) Fix dead links from registers
- (https://github.com/OS2compliance/OS2compliance/issues/131) Fejl i samspillet mellem dokument og opgave ift. dato (Syddjurs)
- (https://github.com/OS2compliance/OS2compliance/issues/134) Intetsigende fejlside
- (https://github.com/OS2compliance/OS2compliance/issues/133) Eksterne links skal åbne på en ny fane
- (https://github.com/OS2compliance/OS2compliance/issues/141) Manglende visning af data
- (https://github.com/OS2compliance/OS2compliance/issues/145) Kopiering af kontrol fejler
- (https://github.com/OS2compliance/OS2compliance/issues/148) Sortering under mine opgaver
- (https://github.com/OS2compliance/OS2compliance/issues/156) Der modtages mail med deadline trods opgaven er løst
- (https://github.com/OS2compliance/OS2compliance/issues/150) Aktiver sorteres ikke alfabetisk (Herning)
- (https://github.com/OS2compliance/OS2compliance/issues/151) Hvis først man sætter en ansvarlig på en behandlingsaktivitet, så kan denne ikke slettes / sættes til blank igen
- (https://github.com/OS2compliance/OS2compliance/issues/153) Ikke muligt at flytte trussel i trusselskatalog
- (https://github.com/OS2compliance/OS2compliance/issues/167) Fejl i risikovurderingen (Jammerbugt)
- (https://github.com/OS2compliance/OS2compliance/issues/168) Tilknytning til slettet IT-system fjernes ikke automatisk på leverandøren når it-systemet slettes
- (https://github.com/OS2compliance/OS2compliance/issues/172) Kan ikke rette Navn på Leverandør
- (https://github.com/OS2compliance/OS2compliance/issues/173) Man kan ikke fjerne relationer på leverandør siden
- (https://github.com/OS2compliance/OS2compliance/issues/179) Tab af data når formål & lovhjemmel opdateres
- (https://github.com/OS2compliance/OS2compliance/issues/176) Søgning på navn fejler hvis ikke der søges på fulde navn
- (https://github.com/OS2compliance/OS2compliance/issues/178) Fejl rækkefølge i NSIS tag rapport
- (https://os2web.atlassian.net/browse/COMPLY-35) Fortegnelse/Formål & lovhjemmel: Artikel 9 er forkert
- (https://os2web.atlassian.net/browse/COMPLY-32) Fortegnelse/Formål & lovhjemmel: Fjern teksten "§6" og "§7"

### Added
- (https://github.com/OS2compliance/OS2compliance/issues/165) Oprettelse af en ny systemtype under aktiver der hedder ”Ydelse”
- (https://os2web.atlassian.net/browse/COMPLY-160) Understøttelse af fk-adgangsstyring
- (https://os2web.atlassian.net/browse/COMPLY-194) Fortegnelse: KL fortegnelsen skal opdateres med oprettelse af en ny behandlingsaktivitet
- (https://os2web.atlassian.net/browse/COMPLY-197) Katalog over foranstaltninger (Syddjurs)
- (https://os2web.atlassian.net/browse/COMPLY-167) Fortegnelse/Konsekvens- og risikovurdering: Risikovurderinger for de tilknyttede IT-systemer der er risikovurderet skal vises under Konsekvens- og Risikovurdering
- (https://os2web.atlassian.net/browse/COMPLY-181) Fortegnelse/Konsekvens- og risikovurdering: Ved valg af konsekvens mangler der tekst med skalabeskrivelse – lige nu står der bare 1, 2, 3 og 4
- (https://os2web.atlassian.net/browse/COMPLY-192) Fortegnelse/Konsekvens- og risikovurdering: Det skal ikke være Gns. vurdering som nu, men max. værdi for kolonnen som vises. Det skal også være max værdi der vises på fortegnelsessiden i kolonnen "konsekvensvurdering"
- (https://os2web.atlassian.net/browse/COMPLY-195) Overblik over hvornår opgaver er løst
- (https://os2web.atlassian.net/browse/COMPLY-196) Udvidelse af antal tegn i tekstfelt
- (https://os2web.atlassian.net/browse/COMPLY-198) Signering af risikovurdering (Syddjurs)
- (https://os2web.atlassian.net/browse/COMPLY-99)  Overblik over ansvarlige der er stoppet og mulighed for at massetildele ejerskab til en anden
- (https://os2web.atlassian.net/browse/COMPLY-130) Mulighed for tilretning af mailtekster
- (https://os2web.atlassian.net/browse/COMPLY-139) (Alle/forsider) Når man klikker tilbage, så skal man komme tilbage til den søgning og sortering man var ved


## [1.1.0] - 2024-03-15

### Fixed

- (Ad-hoc) Links felter alle steder i løsningen er lavet så de kan være 4000 tegn lange.
- (Ad-hoc) Dokumenter: Maks længde på beskrivelses felt ændret fra 255 til ~65000 tegn.
- (Ad-hoc) Aktiver: Sortering på ansvarlig, navn og leverandør fixed
- (https://github.com/OS2compliance/OS2compliance/issues/117) Send til "system ejer" skal være et ord (I risikovurderingen)
- (https://github.com/OS2compliance/OS2compliance/issues/111) Stavefejl i risikovurderingerne
- (https://github.com/OS2compliance/OS2compliance/issues/118) Mine opgaver: Viste ikke kontroller som tidligere var gennemført
- (https://github.com/OS2compliance/OS2compliance/issues/109) Udvidelse af beskrivelsesfeltet for en opgave
- (https://github.com/OS2compliance/OS2compliance/issues/116) Man kan ikke slette en ny trussel

### Changed

- (https://os2web.atlassian.net/browse/COMPLY-85)  Aktiver/Databehandling valgmulighederne ”ingen behandling af personoplysninger” eller "0" tilføjet
- (https://os2web.atlassian.net/browse/COMPLY-14)  Aktiver/Databehandling (gengivet under behandlingsaktivitet)) Der mangler en overskrift over typer af personoplysninger
- (https://os2web.atlassian.net/browse/COMPLY-23)  Behandlingsaktivitet/Fortegnelse Mulighed for at rette overskriften på en behandlingsaktivitet
- (https://os2web.atlassian.net/browse/COMPLY-30)  Dokumenter: hvis et dokument slettes, slettes tilhørende kontroller også
- (https://os2web.atlassian.net/browse/COMPLY-39)  Dokumenter: Når en kontol der vedrører et dokument gennemføres skal det slå igennem på dokumentet ift. hvornår det næste gang skal revideres
- (https://os2web.atlassian.net/browse/COMPLY-113) Dashboard: Søgbar tag kolonne tilføjet 
- (https://os2web.atlassian.net/browse/COMPLY-46)  Dashboard: De tre øverste kasser (brugeroplysninger samt kommende deadline for opgaver og kontroller) skal slettes
- (https://os2web.atlassian.net/browse/COMPLY-36)  Fortegnelse/Databehandling Mulighed for at redigere (slette og tilføje) i typer af personoplysninger
- (https://os2web.atlassian.net/browse/COMPLY-19)  Leverandør: Tilsyn aktiv kolonne tilføjet
- (https://os2web.atlassian.net/browse/COMPLY-40)  Opgavecenter: Status og resultat er blevet slået sammen (>1 md til deadline grå / 30-0 dage til deadline gul / overskredet rød + resultatet)
- (https://os2web.atlassian.net/browse/COMPLY-9)   Opgavecenter: Afdelingsfeltet skal udfyldes automatisk når ansvarlig angives
- (https://os2web.atlassian.net/browse/COMPLY-106) Opgavecenter: Opgaver skal kunne relatere sig til en leverandør
- (https://os2web.atlassian.net/browse/COMPLY-88)  Risikovurdering: Ny brugerflade, nemmere at betjene
- (https://os2web.atlassian.net/browse/COMPLY-88)  Risikovurdering: Overskrift følger med ned når man scroller
- (https://os2web.atlassian.net/browse/COMPLY-88)  Risikovurdering: Kategorier kan folde ud/ind
- (https://os2web.atlassian.net/browse/COMPLY-88)  Risikovurdering: Fagområde forudfyldes med den ansvarliges afdeling
- (https://os2web.atlassian.net/browse/COMPLY-37)  Aktiver: Alle ikke angivne felter sættes default tomme
- (https://os2web.atlassian.net/browse/COMPLY-37)  Fortegnelse: Alle ikke angivne felter sættes default tomme
- (https://os2web.atlassian.net/browse/COMPLY-31)  Fortegnelse: §6 litra f – marker med fed "f), gælder ikke for behandling, som offentlige myndigheder foretager som led i udførelsen af deres opgaver."
- (https://os2web.atlassian.net/browse/COMPLY-27)  Fortegnelse: Feltet til at tilføje relationer (aktiver) under behandlingsaktiviteter må gerne være bredere, så man kan se hele navnet
- (https://os2web.atlassian.net/browse/COMPLY-14)  Fortegnelse/Aktiver: Der mangler en overskrift over typer af personoplysninger
- (https://os2web.atlassian.net/browse/COMPLY-8)   Fortegnelse/Aktiver: Det er ændret så man kan sætte flere ansvarlige på, både afdelinger og personer
- (https://os2web.atlassian.net/browse/COMPLY-34)  Fortegnelse/Formål & lovhjemmel - Artikel 9 j) - slettet
- (https://os2web.atlassian.net/browse/COMPLY-17)  Standard/NSIS: Mulighed for at vælge status "ikke relevant"
- (https://os2web.atlassian.net/browse/COMPLY-16)  Understøttende standarder: Mulighed for at sortere i standarder, så man eksempelvis kun får vist dem i status "ikke klar"
 
### Added
- (https://os2web.atlassian.net/browse/COMPLY-42)  Aktiver: 3. landes overførsel kolonne tilføjet på oversigtssiden
- (https://os2web.atlassian.net/browse/COMPLY-25)  Aktiver: Tilføjet kolonne på oversigtssiden som viser antallet af understøttede behandlingsaktiviteter
- (https://os2web.atlassian.net/browse/COMPLY-105) Aktiver: Mulighed for at markere at et aktiv ikke skal risikovurderes
- (https://os2web.atlassian.net/browse/COMPLY-18)  Aktiver: Flueben på DPIA fanen, hvor der kan vælges "fravalgt" hvilket får farven i fanen til at forsvinde
- (https://os2web.atlassian.net/browse/COMPLY-26)  Behandlingsaktiviteter: kolonne med Ansvarlig forvaltning)
- (https://os2web.atlassian.net/browse/COMPLY-24)  Fortegnelse: kolonne på oversigtssiden der viser hvor mange IT-systemet der understøtter behandlingsaktiviteten
- (https://os2web.atlassian.net/browse/COMPLY-70)  Fortegnelse: Kolonne ved relaterede aktiver hvor det fremgår om aktivet er kritisk eller ej
- (https://os2web.atlassian.net/browse/COMPLY-8)   Opgavecenter: Mulighed for at udskrive kontrol historik
- (https://os2web.atlassian.net/browse/COMPLY-12)  Opgavecenter: Mulighed for at markere i en kontrol/opgave at den skal indgå i årshjul
- (https://os2web.atlassian.net/browse/COMPLY-6)   Opgavecenter: Mulighed for at angive dato interval under historik
- (https://os2web.atlassian.net/browse/COMPLY-2)   Opgavecenter: Mulighed for at kopiere en opgave
- (https://os2web.atlassian.net/browse/COMPLY-113) Opgavecenter: Søgbar tag kolonne tilføjet
- (https://os2web.atlassian.net/browse/COMPLY-109) Opgavecenter: Mulighed for at indsætte et link i en opgave
- (https://os2web.atlassian.net/browse/COMPLY-28)  Opgavecenter: Mulighed for at redigere titlen på en opgave
- (https://os2web.atlassian.net/browse/COMPLY-13)  Rapporter: Mulighed for at udskrive en årshjulsopgave i Excel
- (https://os2web.atlassian.net/browse/COMPLY-88)  Risikovurdering: Kopier funktion til at kopiere en trusselsvurdering
- (https://os2web.atlassian.net/browse/COMPLY-88)  Risikovurdering: Mulighed for at sætte "til stede på møde" (vises også i rapport)
- (https://os2web.atlassian.net/browse/COMPLY-88)  Risikovurdering: Mulighed for at redigere, titel, ansvarlig, fagområde og tilstede på møde
- (https://os2web.atlassian.net/browse/COMPLY-88)  Risikovurdering: Mulighed for at oprette opgaver der relaterer sig til en bestemt trussel
- (https://os2web.atlassian.net/browse/COMPLY-88)  Risikovurdering: Mulighed for at sende risikovurderings rapport til ansvarlig for et aktive/behandlingsaktivitet
- (https://os2web.atlassian.net/browse/COMPLY-88)  Risikovurdering: Mulighed for at sætte et revisions interval der vil danne en tilhørende opgave
- (https://os2web.atlassian.net/browse/COMPLY-90)  Risikovurdering: Hvis man vælger at koble med en konsekvensvurdering fra behandlingsaktiviteterne så skal der i bunden (under knyttede opgaver) listes de behandlingsaktiviteter der er knyttet til aktivet og deres vurderinger
- (https://os2web.atlassian.net/browse/COMPLY-111) Trusselskataloger: Nyt modul for administratorer, giver mulighed for at administrere trusselskataloger 
- (https://os2web.atlassian.net/browse/COMPLY-111) Trusselskataloger: Opret, rediger, og slet trusselskataloger (Sletning kun hvis trusselskataloget ikke er i brug)
- (https://os2web.atlassian.net/browse/COMPLY-111) Trusselskataloger: Mulighed for at sætte trusselskataloger som skjulte
