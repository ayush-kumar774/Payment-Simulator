package com.learn.paymentsimulator.controller;

import static com.learn.paymentsimulator.constants.Constants.IDEMPOTENCY_KEY;

import com.learn.paymentsimulator.dto.RefundRequest;
import com.learn.paymentsimulator.dto.RefundResponse;
import com.learn.paymentsimulator.entity.Refund;
import com.learn.paymentsimulator.service.RefundService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/refunds")
@RequiredArgsConstructor
public class RefundController {

  private final RefundService refundService;

  @PostMapping
  public ResponseEntity<RefundResponse> processRefund(
      @RequestHeader(IDEMPOTENCY_KEY) String idempotencyKey, @RequestBody RefundRequest request) {

    Refund refund =
        refundService.processRefund(
            idempotencyKey, request.getPaymentId(), request.getAmount(), request.getUserId());

    RefundResponse response =
        RefundResponse.builder()
            .refundId(refund.getId())
            .status(refund.getStatus().name())
            .amount(refund.getAmount())
            .build();

    return ResponseEntity.ok(response);
  }
}
