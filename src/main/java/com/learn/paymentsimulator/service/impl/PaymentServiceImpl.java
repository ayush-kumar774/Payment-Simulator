package com.learn.paymentsimulator.service.impl;

import static com.learn.paymentsimulator.constants.Constants.COMPLETED;
import static com.learn.paymentsimulator.constants.Constants.FAILED;
import static com.learn.paymentsimulator.constants.Constants.PAYMENT_PREFIX;
import static com.learn.paymentsimulator.constants.Constants.PROCESSING;
import static com.learn.paymentsimulator.enums.Status.INITIATED;
import static com.learn.paymentsimulator.enums.Status.SUCCESSFUL;

import com.learn.paymentsimulator.entity.Payment;
import com.learn.paymentsimulator.enums.Status;
import com.learn.paymentsimulator.event.PaymentEvent;
import com.learn.paymentsimulator.kafka.PaymentEventProducer;
import com.learn.paymentsimulator.repository.PaymentRepository;
import com.learn.paymentsimulator.service.PaymentService;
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
@RequiredArgsConstructor
@Slf4j
public class PaymentServiceImpl implements PaymentService {

  private final PaymentRepository paymentRepository;
  private final StringRedisTemplate redisTemplate;
  private final PaymentEventProducer eventProducer;

  @Transactional
  @Override
  public Payment processPayment(String idempotencyKey, String userId, BigDecimal amount) {

    if (!StringUtils.hasText(userId)) {
      throw new IllegalArgumentException("UserId cannot be empty");
    }

    if (amount.compareTo(BigDecimal.ZERO) <= 0) {
      throw new IllegalArgumentException("Amount must be positive");
    }

    String key = PAYMENT_PREFIX + idempotencyKey;

    String existing = redisTemplate.opsForValue().get(key);

    if (PROCESSING.equals(existing)) {
      throw new RuntimeException("Request already in progress");
    }

    if (COMPLETED.equals(existing)) {
      return paymentRepository
          .findByIdempotencyKey(idempotencyKey)
          .orElseThrow(() -> new RuntimeException("Inconsistent state"));
    }

    Boolean isNew =
        redisTemplate.opsForValue().setIfAbsent(key, PROCESSING, Duration.ofMinutes(20));

    if (!Boolean.TRUE.equals(isNew)) {
      return paymentRepository
          .findByIdempotencyKey(idempotencyKey)
          .orElseThrow(() -> new RuntimeException("Inconsistent state"));
    }

    Payment payment = null;

    try {
      log.info(
          "EVENT=PAYMENT_PROCESSING txnId={} userId={} amount={}", idempotencyKey, userId, amount);

      payment =
          Payment.builder()
              .idempotencyKey(idempotencyKey)
              .userId(userId)
              .amount(amount)
              .status(INITIATED)
              .build();

      payment = paymentRepository.save(payment);

      simulatePaymentGateway(payment);

      payment.setStatus(SUCCESSFUL);
      payment.setReferenceId(UUID.randomUUID().toString());

      paymentRepository.save(payment);

      redisTemplate.opsForValue().set(key, COMPLETED, Duration.ofMinutes(20));

      log.info(
          "EVENT=PAYMENT_SUCCESS txnId={} userId={} amount={}", idempotencyKey, userId, amount);

      PaymentEvent event =
          PaymentEvent.builder()
              .transactionId(idempotencyKey)
              .userId(userId)
              .type("PAYMENT")
              .status("SUCCESS")
              .message("Payment successful")
              .channel("EMAIL")
              .build();

      log.info("Publishing payment success event {} for userId {} ", event, userId);
      eventProducer.publish(event);
      return payment;

    } catch (Exception e) {

      if (Objects.nonNull(payment)) {
        payment.setStatus(Status.FAILED);
        paymentRepository.save(payment);
      }

      redisTemplate.opsForValue().set(key, FAILED, Duration.ofMinutes(20));

      log.error(
          "EVENT=PAYMENT_FAILED txnId={} userId={} amount={}", idempotencyKey, userId, amount);

      PaymentEvent event =
          PaymentEvent.builder()
              .transactionId(idempotencyKey)
              .userId(userId)
              .type("PAYMENT")
              .status("FAILED")
              .message("Payment failed")
              .channel("EMAIL")
              .build();
      eventProducer.publish(event);

      log.info("Publishing payment failed event {} for userId {} ", event, userId);
      throw e;
    }
  }

  private void simulatePaymentGateway(Payment payment) {
    double random = Math.random();

    if (random < 0.3) {
      throw new RuntimeException("Gateway timeout");
    } else if (random < 0.4) {
      throw new RuntimeException("Bank declined");
    }
  }
}
