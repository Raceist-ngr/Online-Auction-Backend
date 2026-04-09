package com.auction.scheduler;

import com.auction.dto.DTOs.*;
import com.auction.model.Auction;
import com.auction.model.Bid;
import com.auction.repository.AuctionRepository;
import com.auction.repository.BidRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Component
@RequiredArgsConstructor
@Slf4j
public class AuctionScheduler {

    private final AuctionRepository auctionRepository;
    private final BidRepository bidRepository;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Run every 5 seconds to:
     * 1. Activate PENDING auctions whose startTime has passed
     * 2. End ACTIVE auctions whose endTime has passed
     */
    @Scheduled(fixedRate = 5000)
    @Transactional
    public void processAuctions() {
        LocalDateTime now = LocalDateTime.now();

        // Activate pending auctions
        List<Auction> toActivate = auctionRepository.findPendingAuctionsToActivate(now);
        for (Auction auction : toActivate) {
            auction.setStatus(Auction.AuctionStatus.ACTIVE);
            auctionRepository.save(auction);
            log.info("Auction {} activated: '{}'", auction.getId(), auction.getTitle());
        }

        // End expired auctions
        List<Auction> toEnd = auctionRepository.findActiveAuctionsToEnd(now);
        for (Auction auction : toEnd) {
            auction.setStatus(Auction.AuctionStatus.ENDED);

            // Find winner (highest bidder)
            Optional<Bid> winningBid = bidRepository.findTopByAuctionIdOrderByAmountDesc(auction.getId());
            winningBid.ifPresent(bid -> {
                auction.setWinner(bid.getBidder());
                log.info("Auction {} ended. Winner: {} at ₹{}",
                        auction.getId(), bid.getBidder().getName(), bid.getAmount());
            });

            auctionRepository.save(auction);

            // Broadcast auction ended event
            AuctionEndMessage endMsg = AuctionEndMessage.builder()
                    .auctionId(auction.getId())
                    .winner(auction.getWinner() != null ? UserDTO.from(auction.getWinner()) : null)
                    .winningAmount(auction.getCurrentPrice())
                    .eventType("AUCTION_ENDED")
                    .build();

            messagingTemplate.convertAndSend("/topic/auction/" + auction.getId(), endMsg);

            if (auction.getWinner() == null) {
                log.info("Auction {} ended with no bids.", auction.getId());
            }
        }
    }
}
