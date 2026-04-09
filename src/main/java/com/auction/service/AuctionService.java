package com.auction.service;

import com.auction.dto.DTOs.*;
import com.auction.model.Auction;
import com.auction.model.Bid;
import com.auction.model.User;
import com.auction.repository.AuctionRepository;
import com.auction.repository.BidRepository;
import com.auction.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AuctionService {

    private final AuctionRepository auctionRepository;
    private final UserRepository userRepository;
    private final BidRepository bidRepository;

    public List<AuctionDTO> getAllAuctions() {
        return auctionRepository.findAllWithSeller()
                .stream()
                .map(auction -> {
                    AuctionDTO dto = AuctionDTO.from(auction);
                    bidRepository.findTopByAuctionIdOrderByAmountDesc(auction.getId())
                            .ifPresent(bid -> dto.setHighestBid(BidDTO.from(bid)));
                    return dto;
                })
                .collect(Collectors.toList());
    }

    @Transactional
    public AuctionDTO getAuction(Long id) {
        Auction auction = auctionRepository.findByIdWithBids(id)
                .orElseThrow(() -> new RuntimeException("Auction not found: " + id));
        AuctionDTO dto = AuctionDTO.from(auction);
        bidRepository.findTopByAuctionIdOrderByAmountDesc(id)
                .ifPresent(bid -> dto.setHighestBid(BidDTO.from(bid)));
        return dto;
    }

    @Transactional
    public AuctionDTO createAuction(CreateAuctionRequest req, String sellerEmail) {
        User seller = userRepository.findByEmail(sellerEmail)
                .orElseThrow(() -> new RuntimeException("Seller not found"));

        if (req.getEndTime().isBefore(req.getStartTime())) {
            throw new RuntimeException("End time must be after start time");
        }

        Auction auction = new Auction();
        auction.setTitle(req.getTitle());
        auction.setDescription(req.getDescription());
        auction.setBasePrice(req.getBasePrice());
        auction.setCurrentPrice(req.getBasePrice());
        auction.setStartTime(req.getStartTime());
        auction.setEndTime(req.getEndTime());
        auction.setSeller(seller);
        auction.setImageUrl(req.getImageUrl());

        // Set status based on start time
        java.time.LocalDateTime now = java.time.LocalDateTime.now();
        if (req.getStartTime().isBefore(now) || req.getStartTime().isEqual(now)) {
            auction.setStatus(Auction.AuctionStatus.ACTIVE);
        } else {
            auction.setStatus(Auction.AuctionStatus.PENDING);
        }

        Auction saved = auctionRepository.save(auction);
        return AuctionDTO.from(saved);
    }
}
