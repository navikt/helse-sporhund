package no.nav.helse.sporhund.domain

import no.nav.helse.sporhund.domain.testhelpers.*
import java.time.Duration
import java.time.Instant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class DialogTest {
    @Test
    fun `nyesteMelding returnerer den eneste meldingen i en ny dialog`() {
        val fraNavMelding = lagFraNavMelding()
        val dialog = lagDialog(melding = fraNavMelding)

        val nyest = dialog.nyesteMelding()

        assertIs<Dialogmelding.FraNav>(nyest)
        assertEquals(fraNavMelding.id, nyest.id)
    }

    @Test
    fun `nyesteMelding returnerer FraBehandler etter at behandler har svart`() {
        val dialog = lagDialog()
        val fraBehandlerMelding = lagFraBehandlerMelding()
        dialog.nyMelding(fraBehandlerMelding)

        val nyest = dialog.nyesteMelding()

        assertIs<Dialogmelding.FraBehandler>(nyest)
        assertEquals(fraBehandlerMelding.id, nyest.id)
    }

    @Test
    fun `nyesteMelding returnerer siste FraNav etter purring`() {
        val dialog = lagDialog()
        dialog.nyMelding(lagFraBehandlerMelding())
        val purring = lagFraNavMelding()
        dialog.nyMelding(purring)

        val nyest = dialog.nyesteMelding()

        assertIs<Dialogmelding.FraNav>(nyest)
        assertEquals(purring.id, nyest.id)
    }

    @Test
    fun `frist er 21 dager etter den opprinnelige FraNav-meldingen`() {
        val tidspunkt = Instant.parse("2026-05-01T10:00:00Z")
        val fraNavMelding = lagFraNavMelding(opprettet = tidspunkt)
        val dialog = lagDialog(melding = fraNavMelding)

        assertEquals(tidspunkt + Duration.ofDays(21), dialog.frist())
    }

    @Test
    fun `frist endres ikke når behandler svarer`() {
        val tidspunkt = Instant.parse("2026-05-01T10:00:00Z")
        val dialog = lagDialog(melding = lagFraNavMelding(opprettet = tidspunkt))
        dialog.nyMelding(lagFraBehandlerMelding())

        assertEquals(tidspunkt + Duration.ofDays(21), dialog.frist())
    }

    @Test
    fun `frist endres ikke når nav sender ny melding`() {
        val opprinnelig = Instant.parse("2026-05-01T10:00:00Z")
        val dialog = lagDialog(melding = lagFraNavMelding(opprettet = opprinnelig))
        dialog.nyMelding(lagFraBehandlerMelding())
        dialog.nyMelding(lagFraNavMelding(opprettet = Instant.parse("2026-05-15T10:00:00Z")))

        assertEquals(opprinnelig + Duration.ofDays(21), dialog.frist())
    }

    @Test
    fun `status settes til SvarMottatt når behandler sender melding`() {
        val dialog = lagDialog(status = Dialogstatus.ForespørselSendt)

        dialog.nyMelding(lagFraBehandlerMelding())

        assertEquals(Dialogstatus.SvarMottatt, dialog.status)
    }

    @Test
    fun `status settes tilbake til ForespørselSendt når Nav sender ny melding etter svar fra behandler`() {
        val dialog = lagDialog(status = Dialogstatus.ForespørselSendt)
        dialog.nyMelding(lagFraBehandlerMelding())
        assertEquals(Dialogstatus.SvarMottatt, dialog.status)

        dialog.nyMelding(lagFraNavMelding())

        assertEquals(Dialogstatus.ForespørselSendt, dialog.status)
    }

    @Test
    fun `ferdigstill setter status til lukket`() {
        val dialog = lagDialog(status = Dialogstatus.ForespørselSendt)

        dialog.ferdigstill()

        assertEquals(Dialogstatus.DialogLukket, dialog.status)
    }

    @Test
    fun `gjenåpne setter status basert på nyeste melding - nyeste melding er sendt fra Nav`() {
        val dialog = lagDialog()
        dialog.ferdigstill()

        dialog.gjenåpne()

        assertEquals(Dialogstatus.ForespørselSendt, dialog.status)
    }

    @Test
    fun `gjenåpne setter status basert på nyeste melding - nyeste melding er sendt fra behandler`() {
        val dialog = lagDialog()
        dialog.nyMelding(lagFraBehandlerMelding())
        dialog.ferdigstill()

        dialog.gjenåpne()

        assertEquals(Dialogstatus.SvarMottatt, dialog.status)
    }

    @Test
    fun `gjenåpne setter status basert på nyeste melding - nyeste melding er sendt fra systemet`() {
        val dialog = lagDialog()
        dialog.nyMelding(lagFraSystemMelding())
        dialog.ferdigstill()

        dialog.gjenåpne()

        assertEquals(Dialogstatus.PurringSendt, dialog.status)
    }

    @Test
    fun `kvittering på FraNav-melding setter kvitteringMottatt uten å endre status`() {
        val fraNavMelding = lagFraNavMelding()
        val dialog = lagDialog(melding = fraNavMelding)

        dialog.mottaKvittering(fraNavMelding.id, avvist = false)

        assertTrue((dialog.meldinger.single() as Dialogmelding.FraNav).kvitteringMottatt)
        assertEquals(Dialogstatus.ForespørselSendt, dialog.status)
    }

    @Test
    fun `avvist kvittering på FraNav-melding setter kvitteringMottatt og status Avvist`() {
        val fraNavMelding = lagFraNavMelding()
        val dialog = lagDialog(melding = fraNavMelding)

        dialog.mottaKvittering(fraNavMelding.id, avvist = true)

        assertTrue((dialog.meldinger.single() as Dialogmelding.FraNav).kvitteringMottatt)
        assertEquals(Dialogstatus.Avvist, dialog.status)
    }

    @Test
    fun `kvittering på purring setter kvitteringMottatt`() {
        val purring = lagFraSystemMelding()
        val dialog = lagDialog()
        dialog.nyMelding(purring)

        dialog.mottaKvittering(purring.id, avvist = false)

        val lagretPurring = dialog.meldinger.filterIsInstance<Dialogmelding.FraSystem>().single()
        assertTrue(lagretPurring.kvitteringMottatt)
    }

    @Test
    fun `avvist kvittering på purring setter status Avvist`() {
        val purring = lagFraSystemMelding()
        val dialog = lagDialog()
        dialog.nyMelding(purring)

        dialog.mottaKvittering(purring.id, avvist = true)

        assertEquals(Dialogstatus.Avvist, dialog.status)
    }
}
