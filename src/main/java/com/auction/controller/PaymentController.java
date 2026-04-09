package com.auction.controller;

import com.auction.dto.DTOs.*;
import com.auction.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/payments")
@RequiredArgsConstructor
public class PaymentController {

    private final PaymentService paymentService;

    @PostMapping("/process")
    public ResponseEntity<ApiResponse<PaymentResponse>> processPayment(
            @RequestBody PaymentRequest req,
            Authentication authentication) {
        PaymentResponse response = paymentService.processPayment(req.getAuctionId(), authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Payment processed", response));
    }
}
