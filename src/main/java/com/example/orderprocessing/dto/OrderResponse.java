package com.example.orderprocessing.dto;

import com.example.orderprocessing.entity.OrderStatus;
import java.time.LocalDateTime;
import java.util.UUID;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OrderResponse {

    private UUID id;
    private String customerName;
    private String productName;
    private Integer quantity;
    private OrderStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
