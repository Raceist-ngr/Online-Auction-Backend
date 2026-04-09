package com.auction.service;

import com.auction.dto.DTOs.*;
import com.auction.model.*;
import com.auction.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

@Service
@RequiredArgsConstructor
@Slf4j
public class BidService {

    private final BidRepository bidRepository;
    private final AuctionRepository auctionRepository;
    private final AutoBidConfigRepository autoBidConfigRepository;
    private final UserRepository userRepository;
    private final SimpMessagingTemplate messagingTemplate;

    // Per-auction locks to prevent race conditions
    private final ConcurrentHashMap<Long, ReentrantLock> auctionLocks = new ConcurrentHashMap<>();

    private ReentrantLock getLock(Long auctionId) {
        return auctionLocks.computeIfAbsent(auctionId, id -> new ReentrantLock(true));
    }

    // ──────────────────────────────────────────────────────────────
    // PLACE BID (manual or auto)
    // ──────────────────────────────────────────────────────────────
    @Transactional
    public BidDTO placeBid(Long auctionId, BigDecimal amount, String email,
                           boolean isAuto, BigDecimal maxAutoAmount) {

        ReentrantLock lock = getLock(auctionId);
        lock.lock();
        try {
            Auction auction = auctionRepository.findById(auctionId)
                    .orElseThrow(() -> new RuntimeException("Auction not found"));

            if (auction.getStatus() != Auction.AuctionStatus.ACTIVE) {
                throw new RuntimeException("Auction is not active");
            }

            if (amount.compareTo(auction.getCurrentPrice()) <= 0) {
                throw new RuntimeException(
                        "Bid must be higher than current price: ₹" + auction.getCurrentPrice());
            }

            User bidder = userRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("User not found"));

            if (bidder.getId().equals(auction.getSeller().getId())) {
                throw new RuntimeException("Sellers cannot bid on their own auctions");
            }

            // Save the bid
            Bid bid = new Bid();
            bid.setAuction(auction);
            bid.setBidder(bidder);
            bid.setAmount(amount);
            bid.setAutoBid(isAuto);
            bid.setMaxAutoBidAmount(maxAutoAmount);
            bidRepository.save(bid);

            // Update auction current price
            auction.setCurrentPrice(amount);
            auctionRepository.save(auction);

            BidDTO bidDTO = BidDTO.from(bid);

            // Broadcast via WebSocket
            broadcastBidUpdate(auction, bidDTO, isAuto ? "AUTO_BID" : "BID_PLACED");

            log.info("Bid placed: auction={} user={} amount={} isAuto={}",
                    auctionId, email, amount, isAuto);

            // Trigger auto-bid competition after manual bid
            if (!isAuto) {
                triggerAutoBids(auctionId, bidder.getId(), amount);
            }

            return bidDTO;

        } finally {
            lock.unlock();
        }
    }

    // ──────────────────────────────────────────────────────────────
    // AUTO-BID ENGINE
    //
    // Algorithm:
    //   1. Fetch all active auto-bid configs sorted by maxAmount DESC
    //   2. The current high bidder stays unless outbid
    //   3. Find the best competitor (highest maxAmount, not current winner)
    //   4. If competitor can outbid → place auto-bid at currentPrice + increment
    //      (capped at competitor's maxAmount)
    //   5. Previous winner responds if their maxAmount allows
    //   6. Repeat until one side exhausts their budget
    //   7. All intermediate bids are recorded and broadcast in real time
    // ──────────────────────────────────────────────────────────────
    private void triggerAutoBids(Long auctionId, Long currentWinnerId, BigDecimal currentPrice) {

        List<AutoBidConfig> configs = autoBidConfigRepository
                .findActiveConfigsByAuctionId(auctionId);

        if (configs.isEmpty()) return;

        BigDecimal price = currentPrice;
        Long winnerId = currentWinnerId;

        int maxIterations = 200;
        int iterations = 0;

        while (iterations++ < maxIterations) {

            // 🔒 Snapshot variables for lambda (fix for your error)
            final BigDecimal priceSnapshot = price;
            final Long winnerSnapshot = winnerId;

            // 🔍 Find best competitor
            AutoBidConfig competitor = configs.stream()
                    .filter(c -> !c.getUser().getId().equals(winnerSnapshot))
                    .filter(c -> c.getMaxAmount().compareTo(priceSnapshot) > 0)
                    .findFirst()
                    .orElse(null);

            if (competitor == null) {
                log.debug("No competitor can outbid ₹{}, winner stays uid={}", price, winnerId);
                break;
            }

            // 📈 Competitor next bid
            BigDecimal competitorBid = price.add(competitor.getIncrement());

            if (competitorBid.compareTo(competitor.getMaxAmount()) > 0) {
                competitorBid = competitor.getMaxAmount();
            }

            if (competitorBid.compareTo(price) <= 0) break;

            // 💾 Save competitor bid
            Auction auction = auctionRepository.findById(auctionId).orElseThrow();

            Bid compBid = new Bid();
            compBid.setAuction(auction);
            compBid.setBidder(competitor.getUser());
            compBid.setAmount(competitorBid);
            compBid.setAutoBid(true);
            compBid.setMaxAutoBidAmount(competitor.getMaxAmount());

            bidRepository.save(compBid);

            auction.setCurrentPrice(competitorBid);
            auctionRepository.save(auction);

            broadcastBidUpdate(auction, BidDTO.from(compBid), "AUTO_BID");

            log.info("Auto-bid: competitor uid={} bid ₹{}", competitor.getUser().getId(), competitorBid);

            price = competitorBid;
            Long competitorId = competitor.getUser().getId();

            // 🔒 Snapshot again for lambda
            final Long prevWinnerSnapshot = winnerId;

            AutoBidConfig prevWinnerConfig = configs.stream()
                    .filter(c -> c.getUser().getId().equals(prevWinnerSnapshot))
                    .findFirst()
                    .orElse(null);

            // ❌ Previous winner cannot respond
            if (prevWinnerConfig == null || prevWinnerConfig.getMaxAmount().compareTo(price) <= 0) {
                winnerId = competitorId;
                log.info("Previous winner exhausted budget → new winner uid={}", competitorId);
                break;
            }

            // 📈 Previous winner response
            BigDecimal winnerBid = price.add(prevWinnerConfig.getIncrement());

            if (winnerBid.compareTo(prevWinnerConfig.getMaxAmount()) > 0) {
                winnerBid = prevWinnerConfig.getMaxAmount();
            }

            if (winnerBid.compareTo(price) <= 0) {
                winnerId = competitorId;
                break;
            }

            // 💾 Save winner response
            Auction auction2 = auctionRepository.findById(auctionId).orElseThrow();

            Bid winBid = new Bid();
            winBid.setAuction(auction2);
            winBid.setBidder(prevWinnerConfig.getUser());
            winBid.setAmount(winnerBid);
            winBid.setAutoBid(true);
            winBid.setMaxAutoBidAmount(prevWinnerConfig.getMaxAmount());

            bidRepository.save(winBid);

            auction2.setCurrentPrice(winnerBid);
            auctionRepository.save(auction2);

            broadcastBidUpdate(auction2, BidDTO.from(winBid), "AUTO_BID");

            log.info("Auto-bid: prev winner uid={} responds ₹{}", prevWinnerSnapshot, winnerBid);

            price = winnerBid;
            // winnerId remains prevWinnerSnapshot
        }

        log.info("Auto-bid chain complete after {} iterations. Final price=₹{} winner=uid={}",
                iterations, price, winnerId);
    }

    // ──────────────────────────────────────────────────────────────
    // SET AUTO-BID CONFIG
    // ──────────────────────────────────────────────────────────────
    @Transactional
    public void setAutoBid(Long auctionId, SetAutoBidRequest req, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Auction auction = auctionRepository.findById(auctionId)
                .orElseThrow(() -> new RuntimeException("Auction not found"));

        if (auction.getStatus() != Auction.AuctionStatus.ACTIVE) {
            throw new RuntimeException("Can only set auto-bid on active auctions");
        }

        if (auction.getSeller().getId().equals(user.getId())) {
            throw new RuntimeException("Sellers cannot auto-bid on their own auctions");
        }

        BigDecimal increment = (req.getIncrement() != null && req.getIncrement().compareTo(BigDecimal.ONE) >= 0)
                ? req.getIncrement()
                : BigDecimal.valueOf(50);

        // Upsert auto-bid config
        AutoBidConfig config = autoBidConfigRepository
                .findByAuctionIdAndUserId(auctionId, user.getId())
                .orElse(new AutoBidConfig());
        config.setAuction(auction);
        config.setUser(user);
        config.setMaxAmount(req.getMaxAmount());
        config.setIncrement(increment);
        config.setActive(true);
        autoBidConfigRepository.save(config);

        log.info("Auto-bid set: user={} auction={} max=₹{} increment=₹{}",
                email, auctionId, req.getMaxAmount(), increment);

        // Immediately compete if we're not already winning
        Optional<Bid> highestBid = bidRepository.findTopByAuctionIdOrderByAmountDesc(auctionId);
        boolean userIsWinning = highestBid.isPresent()
                && highestBid.get().getBidder().getId().equals(user.getId());

        if (!userIsWinning) {
            BigDecimal currentPrice = highestBid
                    .map(Bid::getAmount)
                    .orElse(auction.getBasePrice());
            BigDecimal nextBid = currentPrice.add(increment);
            if (nextBid.compareTo(req.getMaxAmount()) <= 0) {
                placeBid(auctionId, nextBid, email, true, req.getMaxAmount());
            }
        }
    }

    @Transactional
    public void cancelAutoBid(Long auctionId, String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("User not found"));
        autoBidConfigRepository.findByAuctionIdAndUserId(auctionId, user.getId())
                .ifPresent(config -> {
                    config.setActive(false);
                    autoBidConfigRepository.save(config);
                    log.info("Auto-bid cancelled: user={} auction={}", email, auctionId);
                });
    }

    // ──────────────────────────────────────────────────────────────
    // BID HISTORY
    // ──────────────────────────────────────────────────────────────
    public List<BidDTO> getBidHistory(Long auctionId) {
        return bidRepository.findByAuctionIdWithBidder(auctionId)
                .stream()
                .map(BidDTO::from)
                .toList();
    }

    // ──────────────────────────────────────────────────────────────
    // WEBSOCKET BROADCAST
    // ──────────────────────────────────────────────────────────────
    private void broadcastBidUpdate(Auction auction, BidDTO latestBid, String eventType) {
        long totalBids = bidRepository.countByAuctionId(auction.getId());
        BidUpdateMessage msg = BidUpdateMessage.builder()
                .auctionId(auction.getId())
                .newPrice(auction.getCurrentPrice())
                .highestBidder(latestBid.getBidder())
                .latestBid(latestBid)
                .eventType(eventType)
                .totalBids((int) totalBids)
                .build();
        messagingTemplate.convertAndSend("/topic/auction/" + auction.getId(), msg);
    }
}
