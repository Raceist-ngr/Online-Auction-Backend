package com.auction.dto;

import com.auction.model.Auction;
import com.auction.model.Bid;
import com.auction.model.User;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public class DTOs {

    // ====== AUTH DTOs ======
    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class RegisterRequest {
        private String name;
        private String email;
        private String password;
        private String role;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class LoginRequest {
        private String email;
        private String password;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class AuthResponse {
        private String token;
        private Long userId;
        private String name;
        private String email;
        private String role;
    }

    // ====== USER DTOs ======
    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class UserDTO {
        private Long id;
        private String name;
        private String email;
        private String role;

        public static UserDTO from(User user) {
            return UserDTO.builder()
                .id(user.getId())
                .name(user.getName())
                .email(user.getEmail())
                .role(user.getRole().name())
                .build();
        }
    }

    // ====== AUCTION DTOs ======
    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class CreateAuctionRequest {
        private String title;
        private String description;
        private BigDecimal basePrice;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private String imageUrl;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class AuctionDTO {
        private Long id;
        private String title;
        private String description;
        private BigDecimal basePrice;
        private BigDecimal currentPrice;
        private LocalDateTime startTime;
        private LocalDateTime endTime;
        private String status;
        private UserDTO seller;
        private UserDTO winner;
        private String imageUrl;
        private LocalDateTime createdAt;
        private int totalBids;
        private BidDTO highestBid;

        public static AuctionDTO from(Auction auction) {
            AuctionDTO dto = AuctionDTO.builder()
                .id(auction.getId())
                .title(auction.getTitle())
                .description(auction.getDescription())
                .basePrice(auction.getBasePrice())
                .currentPrice(auction.getCurrentPrice())
                .startTime(auction.getStartTime())
                .endTime(auction.getEndTime())
                .status(auction.getStatus().name())
                .seller(UserDTO.from(auction.getSeller()))
                .imageUrl(auction.getImageUrl())
                .createdAt(auction.getCreatedAt())
                .totalBids(auction.getBids() != null ? auction.getBids().size() : 0)
                .build();
            if (auction.getWinner() != null) {
                dto.setWinner(UserDTO.from(auction.getWinner()));
            }
            return dto;
        }
    }

    // ====== BID DTOs ======
    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class PlaceBidRequest {
        private BigDecimal amount;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class SetAutoBidRequest {
        private BigDecimal maxAmount;
        private BigDecimal increment;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class BidDTO {
        private Long id;
        private Long auctionId;
        private UserDTO bidder;
        private BigDecimal amount;
        private boolean autoBid;
        private LocalDateTime timestamp;

        public static BidDTO from(Bid bid) {
            return BidDTO.builder()
                .id(bid.getId())
                .auctionId(bid.getAuction().getId())
                .bidder(UserDTO.from(bid.getBidder()))
                .amount(bid.getAmount())
                .autoBid(bid.isAutoBid())
                .timestamp(bid.getTimestamp())
                .build();
        }
    }

    // ====== WEBSOCKET DTOs ======
    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class BidUpdateMessage {
        private Long auctionId;
        private BigDecimal newPrice;
        private UserDTO highestBidder;
        private BidDTO latestBid;
        private String eventType; // BID_PLACED, AUCTION_ENDED, AUTO_BID
        private int totalBids;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class AuctionEndMessage {
        private Long auctionId;
        private UserDTO winner;
        private BigDecimal winningAmount;
        private String eventType;
    }

    // ====== PAYMENT DTOs ======
    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class PaymentRequest {
        private Long auctionId;
    }

    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class PaymentResponse {
        private Long paymentId;
        private String transactionId;
        private BigDecimal amount;
        private String status;
        private String message;
    }

    // ====== GENERIC RESPONSE ======
    @Data @NoArgsConstructor @AllArgsConstructor @Builder
    public static class ApiResponse<T> {
        private boolean success;
        private String message;
        private T data;

        public static <T> ApiResponse<T> success(T data) {
            return ApiResponse.<T>builder().success(true).data(data).build();
        }

        public static <T> ApiResponse<T> success(String message, T data) {
            return ApiResponse.<T>builder().success(true).message(message).data(data).build();
        }

        public static <T> ApiResponse<T> error(String message) {
            return ApiResponse.<T>builder().success(false).message(message).build();
        }
    }
}
