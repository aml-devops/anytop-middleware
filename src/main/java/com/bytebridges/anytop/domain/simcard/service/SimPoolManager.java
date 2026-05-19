package com.bytebridges.anytop.domain.simcard.service;

import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;

import org.springframework.stereotype.Component;

import com.bytebridges.anytop.domain.simcard.entity.SimCard;
import com.bytebridges.anytop.domain.simcard.repository.SimCardRepository;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Component
@RequiredArgsConstructor
public class SimPoolManager {

	private final SimCardRepository simCardRepository;

	// operator -> sim queue
	private final Map<String, BlockingQueue<SimCard>> pools = new ConcurrentHashMap<>();

	@PostConstruct
	public void init() {
		List<SimCard> sims = simCardRepository.findByIsActive(true);

		for (SimCard sim : sims) {
			// Fix: Normalize input string to uppercase to avoid mismatch
			String operatorKey = sim.getOperator().toUpperCase();

			// Fix: Dynamically create the queue if it doesn't exist yet
			pools.computeIfAbsent(operatorKey, k -> new LinkedBlockingQueue<>()).offer(sim);

			log.info("SIM_POOL_LOADED operator={} simId={} port={}", operatorKey, sim.getId(), sim.getSimName());
		}

		log.info("SIM_SCHEDULER_INITIALIZED with {} operators", pools.size());
	}

	// =========================
	// ACQUIRE SIM
	// =========================
	public SimCard acquire(String operator) {
		if (operator == null) {
			throw new IllegalArgumentException("Operator cannot be null");
		}

		String operatorKey = operator.toUpperCase();
		BlockingQueue<SimCard> queue = pools.get(operatorKey);

		if (queue == null) {
			throw new RuntimeException("Unsupported operator: " + operator);
		}

		try {
			// Fix: Removed unnecessary null check since take() blocks until an item is
			// present
			SimCard sim = queue.take();

			log.info("SIM_ACQUIRED operator={} simId={} port={}", operatorKey, sim.getId(), sim.getSimName());

			return sim;

		} catch (InterruptedException ex) {
			log.error("Thread interrupted while waiting for SIM operator={}", operatorKey, ex);
			Thread.currentThread().interrupt();
			throw new RuntimeException("Interrupted while waiting for SIM from pool", ex);
		}
	}

	// =========================
	// RELEASE SIM
	// =========================
	public void release(String operator, SimCard sim) {
		if (operator == null || sim == null) {
			return;
		}

		String operatorKey = operator.toUpperCase();
		BlockingQueue<SimCard> queue = pools.get(operatorKey);

		if (queue == null) {
			log.warn("Attempted to release SIM to a non-existent pool: {}", operatorKey);
			return;
		}

		// Using offer is fine, but in an bounded queue or robust system,
		// put() or checking return value ensures resources aren't lost.
		boolean added = queue.offer(sim);

		if (added) {
			log.info("SIM_RELEASED operator={} simId={} port={}", operatorKey, sim.getId(), sim.getSimName());
		} else {
			log.error("FAILED_TO_RELEASE_SIM pool full? operator={} simId={}", operatorKey, sim.getId());
		}
	}

	// =========================
	// AVAILABLE COUNT
	// =========================
	public int available(String operator) {
		if (operator == null)
			return 0;

		BlockingQueue<SimCard> queue = pools.get(operator.toUpperCase());
		return queue == null ? 0 : queue.size();
	}
}