package no.nav.helse.sporhund.infrastructure.kafka

import no.nav.helse.sporhund.application.TransactionProvider
import no.nav.helse.sporhund.application.logg.loggError
import org.apache.kafka.clients.consumer.ConsumerRecord

class DialogmeldingHåndterer(
    private val topics: ReadTopics,
    private val transactionProvider: TransactionProvider,
) {
    fun håndter(record: ConsumerRecord<String, String>) {
        try {
            when (record.topic()) {
                topics.dialogmeldingFraBehandlerTopic -> håndterSvarFraBehandler(transactionProvider, record)
                topics.dialogmeldingStatusTopic -> håndterStatusOppdatering(transactionProvider, record)
            }
        } catch (err: Exception) {
            loggError(
                "Feil ved behandling av Kafka-melding, konsumenten stopper uten å committe meldingen",
                err,
                "recordKey" to record.key(),
                "recordValue" to record.value()?.maskertForesporselSvar(),
            )
            throw err
        }
    }
}
