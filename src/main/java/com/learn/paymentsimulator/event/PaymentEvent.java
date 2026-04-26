package com.learn.paymentsimulator.event;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class PaymentEvent {
  private String transactionId;
  private String userId;
  private String message;
  private String channel;
  private String type; // PAYMENT / REFUND
  private String status; // SUCCESS / FAILED
}
