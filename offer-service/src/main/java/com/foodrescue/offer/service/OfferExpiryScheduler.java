package com.foodrescue.offer.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class OfferExpiryScheduler {

    private static final Logger log = LoggerFactory.getLogger(OfferExpiryScheduler.class);

    private final OfferService offerService;

    public OfferExpiryScheduler(OfferService offerService) {
        this.offerService = offerService;
    }

    @Scheduled(fixedRate = 60_000)
    public void expireEndedOffers() {
        int expired = offerService.expireEndedOffers();
        if (expired > 0) {
            log.info("Expired {} offers whose pickup window ended", expired);
        }
    }
}
