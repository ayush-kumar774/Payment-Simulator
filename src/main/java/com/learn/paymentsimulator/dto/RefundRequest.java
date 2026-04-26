package com.learn.paymentsimulator.dto;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.Data;

@Data
public class RefundRequest {
  private UUID paymentId;
  private BigDecimal amount;
  private String userId;
}
