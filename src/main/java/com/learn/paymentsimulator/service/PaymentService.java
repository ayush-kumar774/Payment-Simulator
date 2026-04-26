package com.learn.paymentsimulator.service;

import com.learn.paymentsimulator.entity.Payment;
import java.math.BigDecimal;

public interface PaymentService {
  Payment processPayment(String idempotencyKey, String userId, BigDecimal amount);
}
