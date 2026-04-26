package com.learn.paymentsimulator.repository;

import com.learn.paymentsimulator.entity.Refund;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface RefundRepository extends JpaRepository<Refund, UUID> {
  @Query(
      """

        SELECT COALESCE(SUM(r.amount), 0)

        FROM Refund r

        WHERE r.paymentId = :paymentId

        AND r.status = 'SUCCESSFUL'

    """)
  BigDecimal getTotalRefundedAmount(UUID paymentId);

  Optional<Refund> findByIdempotencyKey(String idempotencyKey);
}
