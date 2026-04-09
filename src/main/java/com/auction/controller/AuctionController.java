package com.auction.controller;

import com.auction.dto.DTOs.*;
import com.auction.service.AuctionService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auctions")
@RequiredArgsConstructor
public class AuctionController {

    private final AuctionService auctionService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<AuctionDTO>>> getAllAuctions() {
        return ResponseEntity.ok(ApiResponse.success(auctionService.getAllAuctions()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<AuctionDTO>> getAuction(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.success(auctionService.getAuction(id)));
    }
    @PreAuthorize("hasRole('SELLER')")
    @PostMapping
    public ResponseEntity<ApiResponse<AuctionDTO>> createAuction(
            @RequestBody CreateAuctionRequest req,
            Authentication authentication) {
        return ResponseEntity.ok(ApiResponse.success(
                "Auction created", auctionService.createAuction(req, authentication.getName())));
    }
}
