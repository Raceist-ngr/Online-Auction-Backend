package com.auction.service;

import com.auction.dto.DTOs.*;
import com.auction.model.Auction;
import com.auction.model.Payment;
import com.auction.model.User;
import com.auction.repository.AuctionRepository;
import com.auction.repository.PaymentRepository;
import com.auction.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final AuctionRepository auctionRepository;
    private final UserRepository userRepository;

    @Transactional
    public PaymentResponse processPayment(Long auctionId, String payerEmail) {
        Auction auction = auctionRepository.findById(auctionId)
                .orElseThrow(() -> new RuntimeException("Auction not found"));

        if (auction.getStatus() != Auction.AuctionStatus.ENDED) {
            throw new RuntimeException("Auction has not ended yet");
        }

        if (auction.getWinner() == null) {
            throw new RuntimeException("No winner for this auction");
        }

        User payer = userRepository.findByEmail(payerEmail)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!auction.getWinner().getId().equals(payer.getId())) {
            throw new RuntimeException("Only the auction winner can make payment");
        }

        // Check if payment already exists
        if (paymentRepository.findByAuctionId(auctionId).isPresent()) {
            throw new RuntimeException("Payment already processed for this auction");
        }

        // Simulate payment (90% success rate)
        boolean paymentSuccess = Math.random() < 0.9;
        String txnId = "TXN-" + UUID.randomUUID().toString().toUpperCase().replace("-", "").substring(0, 16);

        Payment payment = new Payment();
        payment.setAuction(auction);
        payment.setPayer(payer);
        payment.setAmount(auction.getCurrentPrice());
        payment.setTransactionId(txnId);
        payment.setStatus(paymentSuccess ? Payment.PaymentStatus.SUCCESS : Payment.PaymentStatus.FAILED);
        payment.setPaidAt(LocalDateTime.now());
        paymentRepository.save(payment);

        log.info("Payment processed: auction={} txn={} status={}", auctionId, txnId,
                payment.getStatus());

        return PaymentResponse.builder()
                .paymentId(payment.getId())
                .transactionId(txnId)
                .amount(auction.getCurrentPrice())
                .status(payment.getStatus().name())
                .message(paymentSuccess ? "Payment successful!" : "Payment declined. Please retry.")
                .build();
    }
}
