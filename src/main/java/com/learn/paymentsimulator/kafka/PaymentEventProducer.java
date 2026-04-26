package com.learn.paymentsimulator.kafka;

import static com.learn.paymentsimulator.constants.Constants.NOTIFICATION_TOPIC;

import com.learn.paymentsimulator.event.PaymentEvent;
import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class PaymentEventProducer {

  private final KafkaTemplate<String, PaymentEvent> kafkaTemplate;
  private static final String TOPIC = NOTIFICATION_TOPIC;

  public void publish(PaymentEvent event) {
    kafkaTemplate.send(TOPIC, event.getTransactionId(), event);
  }
}
