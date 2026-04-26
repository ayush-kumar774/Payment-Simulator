package com.learn.paymentsimulator.service.impl;

import static com.learn.paymentsimulator.constants.Constants.COMPLETED;
import static com.learn.paymentsimulator.constants.Constants.FAILED;
import static com.learn.paymentsimulator.constants.Constants.PROCESSING;
import static com.learn.paymentsimulator.constants.Constants.REFUND_PREFIX;

import com.learn.paymentsimulator.entity.Payment;
import com.learn.paymentsimulator.entity.Refund;
import com.learn.paymentsimulator.enums.Status;
import com.learn.paymentsimulator.event.PaymentEvent;
import com.learn.paymentsimulator.kafka.PaymentEventProducer;
import com.learn.paymentsimulator.repository.PaymentRepository;
import com.learn.paymentsimulator.repository.RefundRepository;
import com.learn.paymentsimulator.service.RefundService;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Objects;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
@Slf4j
@RequiredArgsConstructor
public class RefundServiceImpl implements RefundService {

  private final RefundRepository refundRepository;
  private final PaymentRepository paymentRepository;
  private final StringRedisTemplate redisTemplate;
  private final PaymentEventProducer eventProducer;

  @Override
  @Transactional
  public Refund processRefund(
      String idempotencyKey, UUID paymentId, BigDecimal amount, String userId) {

    if (!StringUtils.hasText(userId)) {
      throw new IllegalArgumentException("UserId cannot be empty");
    }

    if (amount.compareTo(BigDecimal.ZERO) <= 0) {
      throw new IllegalArgumentException("Refund amount must be positive");
    }

    String key = REFUND_PREFIX.concat(idempotencyKey);

    String existing = redisTemplate.opsForValue().get(key);

    if (PROCESSING.equals(existing)) {
      throw new RuntimeException("Refund already in progress");
    }

    if (COMPLETED.equals(existing)) {
      return refundRepository
          .findByIdempotencyKey(idempotencyKey)
          .orElseThrow(() -> new RuntimeException("Inconsistent state"));
    }

    Boolean isNew =
        redisTemplate.opsForValue().setIfAbsent(key, PROCESSING, Duration.ofMinutes(20));

    if (!Boolean.TRUE.equals(isNew)) {
      return refundRepository
          .findByIdempotencyKey(idempotencyKey)
          .orElseThrow(() -> new RuntimeException("Inconsistent state"));
    }

    Refund refund = null;

    try {
      log.info(
          "EVENT=REFUND_PROCESSING txnId={} userId={} amount={}", idempotencyKey, userId, amount);

      Payment payment =
          paymentRepository
              .findByIdForUpdate(paymentId)
              .orElseThrow(() -> new RuntimeException("Payment not found"));

      if (!Status.SUCCESSFUL.equals(payment.getStatus())) {
        throw new RuntimeException("Refund allowed only for successful payments");
      }

      BigDecimal totalRefunded = refundRepository.getTotalRefundedAmount(paymentId);

      BigDecimal remaining = payment.getAmount().subtract(totalRefunded);

      if (amount.compareTo(remaining) > 0) {
        throw new RuntimeException("Refund exceeds remaining amount. Remaining = " + remaining);
      }

      refund =
          Refund.builder()
              .idempotencyKey(idempotencyKey)
              .paymentId(paymentId)
              .userId(userId)
              .amount(amount)
              .status(Status.INITIATED)
              .build();

      refund = refundRepository.save(refund);

      simulateRefundGateway();

      refund.setStatus(Status.SUCCESSFUL);
      refundRepository.save(refund);

      redisTemplate.opsForValue().set(key, COMPLETED, Duration.ofMinutes(20));

      log.info("EVENT=REFUND_SUCCESS txnId={} userId={} amount={}", idempotencyKey, userId, amount);

      PaymentEvent event = PaymentEvent.builder()
              .transactionId(idempotencyKey)
              .userId(userId)
              .type("REFUND")
              .status("SUCCESS")
              .message("Refund successful")
              .channel("EMAIL")
              .build();

      eventProducer.publish(event);

      log.info("Publishing refund success event {} for userId {} ", event, userId);

      return refund;

    } catch (Exception e) {
      if (Objects.nonNull(refund)) {
        refund.setStatus(Status.FAILED);
        refundRepository.save(refund);
      }

      redisTemplate.opsForValue().set(key, FAILED, Duration.ofMinutes(20));

      log.info("EVENT=REFUND_FAILED txnId={} userId={} amount={}", idempotencyKey, userId, amount);

      PaymentEvent event = PaymentEvent.builder()
              .transactionId(idempotencyKey)
              .userId(userId)
              .type("REFUND")
              .status("FAILED")
              .message("Refund failed")
              .channel("EMAIL")
              .build();

      eventProducer.publish(event);
      log.error("Publishing refund failed event {} for userId {} ", event, userId);

      throw e;
    }
  }

  private void simulateRefundGateway() {
    double random = Math.random();

    if (random < 0.3) {
      throw new RuntimeException("Refund gateway timeout");
    } else if (random < 0.4) {
      throw new RuntimeException("Bank declined refund");
    }
  }
}
