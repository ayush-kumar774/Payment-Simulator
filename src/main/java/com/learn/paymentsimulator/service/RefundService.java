package com.learn.paymentsimulator.service;

import com.learn.paymentsimulator.entity.Refund;
import java.math.BigDecimal;
import java.util.UUID;

public interface RefundService {
  Refund processRefund(String idempotencyKey, UUID paymentId, BigDecimal amount, String userId);
}
