package com.foodrescue.reservation.client;

import java.util.UUID;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

@FeignClient(
        name = "offer-service",
        fallbackFactory = OfferClientFallbackFactory.class)
public interface OfferClient {

    @GetMapping("/api/offers/{id}")
    OfferInfo getOffer(@PathVariable("id") UUID id);

    @PostMapping("/api/offers/internal/{id}/decrement")
    OfferInfo decrement(@PathVariable("id") UUID id, @RequestParam("quantity") int quantity);

    @PostMapping("/api/offers/internal/{id}/increment")
    OfferInfo increment(@PathVariable("id") UUID id, @RequestParam("quantity") int quantity);
}
