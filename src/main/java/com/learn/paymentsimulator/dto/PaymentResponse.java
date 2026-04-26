package com.learn.paymentsimulator.dto;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PaymentResponse {
  private UUID paymentId;
  private String status;
  private BigDecimal amount;
  private String referenceId;
}
