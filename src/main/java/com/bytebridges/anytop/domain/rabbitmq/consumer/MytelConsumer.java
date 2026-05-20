package com.bytebridges.anytop.domain.rabbitmq.consumer;

import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Component;

import com.bytebridges.anytop.config.RabbitMQConfig;
import com.bytebridges.anytop.domain.rabbitmq.GsmWorker;
import com.bytebridges.anytop.domain.transaction.dto.TopupMessage;
import com.bytebridges.anytop.domain.transaction.entity.Transaction;
import com.bytebridges.anytop.domain.transaction.repository.TransactionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class MytelConsumer {

	private final TransactionRepository transactionRepository;
	private final GsmWorker gsmWorker;
	private final TaskExecutor gsmExecutor;

	@RabbitListener(queues = RabbitMQConfig.MYTEL_QUEUE, concurrency = "5")
	public void process(TopupMessage message) {

		long start = System.currentTimeMillis();

		try {

			log.info("MYTEL_MESSAGE_RECEIVED txnId={} messageId={}", message.getTxnId(), message.getMessageId());

			// STEP 1
			// load transaction
			//Transaction txn = transactionRepository.findById(message.getTxnId()).orElseThrow(() -> new RuntimeException("Transaction not found: " + message.getTxnId()));
			Transaction txn = transactionRepository.findByMessageId(message.getMessageId()).orElseThrow(() -> new RuntimeException("Transaction not found: " + message.getTxnId()));
			
			// STEP 2
			// idempotency check
			if ("PROCESSING".equals(txn.getStatus()) || "SUCCESS".equals(txn.getStatus())) {

				log.warn("MYTEL_DUPLICATE_SKIPPED txnId={} status={}", txn.getId(), txn.getStatus());

				return;
			}

			// STEP 3
			// mark processing
			Long txnId = txn.getId();
			int updated = transactionRepository.markProcessing(txnId);

			if (updated == 0) {
			    log.warn("MYTEL_DUPLICATE_SKIPPED txnId={}", txnId);
			    return;
			}

			//log.info("MYTEL_PROCESSING_STARTED txnId={}", txnId);

			// STEP 4
			// dispatch async worker
			gsmExecutor.execute(() -> {

				try {

					gsmWorker.execute(txn.getId());

				} catch (Exception ex) {

					log.error("MYTEL_WORKER_FAILED txnId={} error={}", txn.getId(), ex.getMessage(), ex);
				}
			});

			long duration = System.currentTimeMillis() - start;

			//log.info("MYTEL_DISPATCHED txnId={} durationMs={}", txn.getId(), duration);

		} catch (Exception ex) {

			log.error("MYTEL_CONSUMER_ERROR txnId={} error={}", message.getTxnId(), ex.getMessage(), ex);
		}
	}
}