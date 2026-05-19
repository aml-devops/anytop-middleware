package com.bytebridges.anytop.domain.rabbitmq;

import org.springframework.stereotype.Service;

import com.bytebridges.anytop.domain.eloadengine.router.UssdTopupEngine;
import com.bytebridges.anytop.domain.simcard.entity.SimCard;
import com.bytebridges.anytop.domain.simcard.repository.SimCardRepository;
import com.bytebridges.anytop.domain.simcard.service.SimPoolManager;
import com.bytebridges.anytop.domain.transaction.entity.Transaction;
import com.bytebridges.anytop.domain.transaction.enums.Operator;
import com.bytebridges.anytop.domain.transaction.enums.TxnStatus;
import com.bytebridges.anytop.domain.transaction.repository.TransactionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
@RequiredArgsConstructor
public class GsmWorker {

	private final TransactionRepository transactionRepository;
	private final SimCardRepository simCardRepository;
	private final UssdTopupEngine ussdTopupEngine;
	private final SimPoolManager simPoolManager;

	public void execute(Long txnId) {

		//Transaction txn = transactionRepository.findById(txnId).orElseThrow();
		
		Transaction txn = transactionRepository.findById(txnId)
		        .orElseThrow(() ->
		                new RuntimeException("Transaction not found: " + txnId));

		SimCard sim = null;

		try {
			/**
			 * 1 application instance ONLY
			 * But if later you scale horizontally:
			 * App-1, App-2, App-3
			 */
			// acquire from memory pool
			sim = simPoolManager.acquire(txn.getOperator());
			
			// Uncomment later
			TxnStatus result = ussdTopupEngine.route(Operator.from(txn.getOperator()), txn.getId(), sim.getSimName(), sim.getPassword(), txn.getPhoneNumber(), String.valueOf(txn.getAmount()));

			//txn.setSimId(sim.getId());
			
			// Uncomment later
			//txn.setStatus(result == TxnStatus.SUCCESS ? "SUCCESS" : "FAILED");
			
			/**
			txn.setStatus(
			        result == TxnStatus.SUCCESS
			                ? TxnStatus.SUCCESS
			                : TxnStatus.FAILED
			); */
			
			// Remove later
			//TxnStatus result = TxnStatus.SUCCESS;
			//txn.setStatus("SUCCESS");
			
			//transactionRepository.save(txn);
			
			boolean success = result == TxnStatus.SUCCESS;
			
			if (success) {

				// STEP 3 : Deduct SIM Balance
				//sim.setBalance(sim.getBalance() - txn.getAmount());
				//simCardRepository.save(sim);
				int updated = simCardRepository.deductBalance(sim.getId(), txn.getAmount());
				
				if (updated == 0) {

				    log.error(
				        "BALANCE_DEDUCT_FAILED sim={} amount={}",
				        sim.getSimName(),
				        txn.getAmount()
				    );

				    throw new RuntimeException("Insufficient SIM balance");
				}
			}
			
			transactionRepository.completeTransaction(
				    txn.getId(),
				    result == TxnStatus.SUCCESS
				        ? "SUCCESS"
				        : "FAILED",
				    sim.getId()
				);

			//log.info("TOPUP_DONE txnId={} result={}", txnId, result);
			log.info(
			        "TOPUP_DONE txnId={} operator={} simId={} port={} result={}",
			        txnId,
			        txn.getOperator(),
			        sim.getId(),
			        sim.getSimName(),
			        result
			);

		} catch (Exception ex) {

			//txn.setStatus(TxnStatus.FAILED);

			//transactionRepository.save(txn);
			
			transactionRepository.markSystemFailed(txn.getId());

			log.error("TOPUP_ERROR txnId={} error={}", txnId, ex.getMessage(), ex);

		} finally {

			// VERY IMPORTANT
			if (sim != null) {
				simPoolManager.release(txn.getOperator(), sim);
			}
		}
	}
}