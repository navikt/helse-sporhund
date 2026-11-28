# Sporhund

Samler dialogmeldinger mellom saksbehandlere av sykepenger og behandlere (for eksempel fastleger) på ett sted. Sporhund er backend for dialogmeldinger i Speil.

## Hva appen gjør

- Lar saksbehandlere i Speil sende dialogmeldinger til behandlere, lese svarene og hente vedlegg.
- Kobler hver utgående dialogmelding til svarene som kommer inn.
- Lager PDF av utgående meldinger og journalfører dem.
- Sender purring til behandleren når fristen for å svare har gått ut. Dette gjør en egen jobb (`sporhund-purring`) som kjører hver natt.
- Svarer `padm2` (iSYFO) på om Sporhund har tatt inn et svar fra en behandler, slik at `padm2` vet om den skal rute meldingen selv.

Sporhund integrerer med Tilgangsmaskinen for [populasjonstilgangskontroll](https://confluence.adeo.no/spaces/TM/pages/628888614/Intro+til+Tilgangsmaskinen#IntrotilTilgangsmaskinen-Slikfungererl%C3%B8sningen).

Sporhund bruker en felles personpseudoid-løsning for å identifisere en person.

## Integrasjoner

- **Mottar** HTTP-kall fra Speil (Azure AD) og fra `padm2` (iSYFO).
- **Mottar** dialogmeldinger fra behandlere på topicen `teamsykefravr.dialogmelding` og status på sendte meldinger på `teamsykefravr.behandler-dialogmelding-status`.
- **Henter** tilgangsvurderinger fra Tilgangsmaskinen og vedlegg fra `padm2`.
- **Lager** PDF-ene med [sprinter](https://github.com/navikt/helse-sprinter).
- **Journalfører** i Joark (`dokarkiv`).
- **Sender** dialogmeldinger til behandlere på topicen `teamsykefravr.isdialogmelding-behandler-dialogmelding-bestilling`.

## Henvendelser
Sporhund eies og forvaltes av Team SAS (Saksbehandling av Sykepenger). Vi kan nås på slack #sykepenger-værsågod
