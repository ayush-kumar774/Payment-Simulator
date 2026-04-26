package com.learn.paymentsimulator.dto;

import java.math.BigDecimal;
import lombok.Data;

@Data
public class PaymentRequest {
  private String userId;
  private BigDecimal amount;
}
