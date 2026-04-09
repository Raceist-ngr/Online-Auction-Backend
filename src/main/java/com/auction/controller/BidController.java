package com.auction.controller;

import com.auction.dto.DTOs.*;
import com.auction.service.BidService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/auctions/{auctionId}")
@RequiredArgsConstructor
public class BidController {

    private final BidService bidService;

    @PostMapping("/bids")
    public ResponseEntity<ApiResponse<BidDTO>> placeBid(
            @PathVariable Long auctionId,
            @RequestBody PlaceBidRequest req,
            Authentication authentication) {
        BidDTO bid = bidService.placeBid(
                auctionId, req.getAmount(), authentication.getName(), false, null);
        return ResponseEntity.ok(ApiResponse.success("Bid placed successfully", bid));
    }

    @GetMapping("/bids")
    public ResponseEntity<ApiResponse<List<BidDTO>>> getBidHistory(@PathVariable Long auctionId) {
        return ResponseEntity.ok(ApiResponse.success(bidService.getBidHistory(auctionId)));
    }

    @PostMapping("/auto-bid")
    public ResponseEntity<ApiResponse<String>> setAutoBid(
            @PathVariable Long auctionId,
            @RequestBody SetAutoBidRequest req,
            Authentication authentication) {
        bidService.setAutoBid(auctionId, req, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Auto-bid activated", null));
    }

    @DeleteMapping("/auto-bid")
    public ResponseEntity<ApiResponse<String>> cancelAutoBid(
            @PathVariable Long auctionId,
            Authentication authentication) {
        bidService.cancelAutoBid(auctionId, authentication.getName());
        return ResponseEntity.ok(ApiResponse.success("Auto-bid cancelled", null));
    }
}
