package com.bytebridges.anytop.domain.rabbitmq.service;

import com.bytebridges.anytop.domain.transaction.dto.TopupMessage;
import com.bytebridges.anytop.domain.transaction.entity.Transaction;
import com.bytebridges.anytop.domain.transaction.repository.TransactionRepository;
import com.bytebridges.anytop.domain.transaction.service.TransactionCommandService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

@RequiredArgsConstructor
@Slf4j
@Service
public class TopupConsumerService {

	private final TransactionRepository txnRepo;
	private final TransactionCommandService transactionCommandService;
	
	/**
	public void process(TopupMessage message, String operator) {

		long start = System.currentTimeMillis();

		log.info("{}_CONSUMER_RECEIVED txnId={} messageId={}", operator, message.getTxnId(), message.getMessageId());

		try {

			Transaction txn = txnRepo.findById(message.getTxnId())
					.orElseThrow(() -> new RuntimeException("Transaction not found"));

			//transactionCommandService.startProcessing(txn);
			//transactionCommandService.processTopup(txn);

			long duration = System.currentTimeMillis() - start;

			log.info("{}_CONSUMER_COMPLETED txnId={} status={} durationMs={}", operator, txn.getId(), txn.getStatus(),
					duration);

		} catch (Exception ex) {

			long duration = System.currentTimeMillis() - start;

			log.error("{}_CONSUMER_FAILED txnId={} durationMs={}", operator, message.getTxnId(), duration, ex);
		}
	} */
}