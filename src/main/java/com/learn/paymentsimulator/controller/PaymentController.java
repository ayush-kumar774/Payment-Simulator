package com.learn.paymentsimulator.controller;

import static com.learn.paymentsimulator.constants.Constants.IDEMPOTENCY_KEY;

import com.learn.paymentsimulator.dto.PaymentRequest;
import com.learn.paymentsimulator.dto.PaymentResponse;
import com.learn.paymentsimulator.entity.Payment;
import com.learn.paymentsimulator.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
public class PaymentController {

  private final PaymentService paymentService;

  @PostMapping
  public ResponseEntity<PaymentResponse> processPayment(
      @RequestHeader(IDEMPOTENCY_KEY) String idempotencyKey, @RequestBody PaymentRequest request) {

    Payment payment =
        paymentService.processPayment(idempotencyKey, request.getUserId(), request.getAmount());

    PaymentResponse response =
        PaymentResponse.builder()
            .paymentId(payment.getId())
            .status(payment.getStatus().name())
            .amount(payment.getAmount())
            .referenceId(payment.getReferenceId())
            .build();

    return ResponseEntity.ok(response);
  }
}
