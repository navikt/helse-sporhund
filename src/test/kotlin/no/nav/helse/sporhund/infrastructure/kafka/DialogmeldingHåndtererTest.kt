package no.nav.helse.sporhund.infrastructure.kafka

import no.nav.helse.sporhund.application.InMemoryTransactionProvider
import no.nav.helse.sporhund.application.kommando.KnyttJournalpostTilDialog
import no.nav.helse.sporhund.domain.Dialogmelding
import no.nav.helse.sporhund.domain.Dialogstatus
import no.nav.helse.sporhund.domain.testhelpers.lagDialog
import no.nav.helse.sporhund.domain.testhelpers.lagFraNavMelding
import no.nav.helse.sporhund.domain.testhelpers.lagFraSystemMelding
import no.nav.helse.sporhund.infrastructure.db.objectMapper
import no.nav.helse.sporhund.infrastructure.kafka.testhelpers.lagDialogmeldingFraBehandlerKafkaDto
import org.apache.kafka.clients.consumer.ConsumerRecord
import java.time.OffsetDateTime
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DialogmeldingHåndtererTest {
    private val dialogmeldingFraBehandlerTopic = "dialogmelding-fra-behandler-topic"
    private val dialogmeldingStatusTopic = "dialogmelding-status"
    private val transactionProvider = InMemoryTransactionProvider()
    private val håndterer =
        DialogmeldingHåndterer(
            topics = ReadTopics(dialogmeldingFraBehandlerTopic, dialogmeldingStatusTopic),
            transactionProvider = transactionProvider,
        )

    @Test
    fun `knytter svar fra behandler til dialog`() {
        val dialog = lagDialog()
        transactionProvider.dialogRepository.lagre(dialog)
        val journalpostId = "JP-svar"

        håndterer.håndter(
            lagRecord(
                dialogmeldingFraBehandlerTopic,
                objectMapper.writeValueAsString(
                    lagDialogmeldingFraBehandlerKafkaDto(conversationRef = dialog.conversationRef.value.toString(), journalpostId = journalpostId),
                ),
            ),
        )

        val funnet = transactionProvider.dialogRepository.finnDialog(dialog.conversationRef)
        assertNotNull(funnet)
        assertEquals(2, funnet.meldinger.size)
        val knytning =
            transactionProvider.kommandoKø
                .kommandoer()
                .filterIsInstance<KnyttJournalpostTilDialog>()
                .single()
        assertEquals(journalpostId, knytning.journalpostId)
        assertEquals(dialog.conversationRef, knytning.conversationRef)
    }

    @Test
    fun `OK status setter kvitteringMottatt på FraNav-melding`() {
        val fraNavMelding = lagFraNavMelding()
        val dialog = lagDialog(melding = fraNavMelding)
        transactionProvider.dialogRepository.lagre(dialog)

        håndterer.håndter(lagStatusRecord(bestillingUuid = fraNavMelding.id.value, status = "OK"))

        val lagretDialog = transactionProvider.dialogRepository.finnDialog(dialog.conversationRef)
        assertNotNull(lagretDialog)
        val melding = lagretDialog.meldinger.first() as Dialogmelding.FraNav
        assertTrue(melding.kvitteringMottatt)
        assertEquals(Dialogstatus.ForespørselSendt, lagretDialog.status)
    }

    @Test
    fun `AVVIST status setter kvitteringMottatt og endrer status til Avvist`() {
        val fraNavMelding = lagFraNavMelding()
        val dialog = lagDialog(melding = fraNavMelding)
        transactionProvider.dialogRepository.lagre(dialog)

        håndterer.håndter(lagStatusRecord(bestillingUuid = fraNavMelding.id.value, status = "AVVIST"))

        val lagretDialog = transactionProvider.dialogRepository.finnDialog(dialog.conversationRef)
        assertNotNull(lagretDialog)
        val melding = lagretDialog.meldinger.first() as Dialogmelding.FraNav
        assertTrue(melding.kvitteringMottatt)
        assertEquals(Dialogstatus.Avvist, lagretDialog.status)
    }

    @Test
    fun `OK status setter kvitteringMottatt på FraSystem-melding (purring)`() {
        val fraSystemMelding = lagFraSystemMelding()
        val dialog = lagDialog(melding = lagFraNavMelding())
        dialog.nyMelding(fraSystemMelding)
        transactionProvider.dialogRepository.lagre(dialog)

        håndterer.håndter(lagStatusRecord(bestillingUuid = fraSystemMelding.id.value, status = "OK"))

        val lagretDialog = transactionProvider.dialogRepository.finnDialog(dialog.conversationRef)
        assertNotNull(lagretDialog)
        val purring = lagretDialog.meldinger.filterIsInstance<Dialogmelding.FraSystem>().first()
        assertTrue(purring.kvitteringMottatt)
    }

    @Test
    fun `AVVIST status på purring endrer status til Avvist`() {
        val fraSystemMelding = lagFraSystemMelding()
        val dialog = lagDialog(melding = lagFraNavMelding())
        dialog.nyMelding(fraSystemMelding)
        transactionProvider.dialogRepository.lagre(dialog)

        håndterer.håndter(lagStatusRecord(bestillingUuid = fraSystemMelding.id.value, status = "AVVIST"))

        val lagretDialog = transactionProvider.dialogRepository.finnDialog(dialog.conversationRef)
        assertNotNull(lagretDialog)
        assertEquals(Dialogstatus.Avvist, lagretDialog.status)
    }

    @Test
    fun `ukjent status ignoreres og endrer ikke dialog`() {
        val fraNavMelding = lagFraNavMelding()
        val dialog = lagDialog(melding = fraNavMelding)
        transactionProvider.dialogRepository.lagre(dialog)

        håndterer.håndter(lagStatusRecord(bestillingUuid = fraNavMelding.id.value, status = "SENDT"))

        val lagretDialog = transactionProvider.dialogRepository.finnDialog(dialog.conversationRef)
        assertNotNull(lagretDialog)
        val melding = lagretDialog.meldinger.first() as Dialogmelding.FraNav
        assertFalse(melding.kvitteringMottatt)
        assertEquals(Dialogstatus.ForespørselSendt, lagretDialog.status)
    }

    @Test
    fun `bestillingUuid uten match ignoreres uten feil`() {
        håndterer.håndter(lagStatusRecord(bestillingUuid = UUID.randomUUID(), status = "OK"))

        assertTrue(transactionProvider.dialogRepository.finnÅpneDialoger().isEmpty())
    }

    @Test
    fun `kaster feilen videre når meldingen ikke kan behandles`() {
        assertFails { håndterer.håndter(lagRecord(dialogmeldingFraBehandlerTopic, "ikke json")) }
        assertFails { håndterer.håndter(lagRecord(dialogmeldingStatusTopic, "ikke json")) }
    }

    private fun lagStatusRecord(
        bestillingUuid: UUID,
        status: String,
    ) = lagRecord(
        dialogmeldingStatusTopic,
        objectMapper.writeValueAsString(
            DialogmeldingStatusKafkaDto(
                uuid = UUID.randomUUID().toString(),
                createdAt = OffsetDateTime.now(),
                status = status,
                tekst = null,
                bestillingUuid = bestillingUuid.toString(),
            ),
        ),
    )

    private fun lagRecord(
        topic: String,
        value: String,
    ) = ConsumerRecord<String, String>(topic, 0, 0, null, value)
}
