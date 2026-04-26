package com.learn.paymentsimulator.dto;

import java.math.BigDecimal;
import java.util.UUID;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class RefundResponse {
  private UUID refundId;
  private String status;
  private BigDecimal amount;
}
