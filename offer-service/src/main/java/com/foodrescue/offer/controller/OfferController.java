package com.foodrescue.offer.controller;

import com.foodrescue.offer.config.CurrentUser;
import com.foodrescue.offer.dto.OfferRequest;
import com.foodrescue.offer.dto.OfferResponse;
import com.foodrescue.offer.model.OfferStatus;
import com.foodrescue.offer.service.OfferService;
import com.foodrescue.offer.service.OfferStockService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/offers")
public class OfferController {

    private final OfferService offerService;
    private final OfferStockService stockService;

    public OfferController(OfferService offerService, OfferStockService stockService) {
        this.offerService = offerService;
        this.stockService = stockService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OfferResponse create(
            HttpServletRequest request,
            @Valid @RequestBody OfferRequest offerRequest) {
        UUID restaurantId = CurrentUser.requireRestaurantId(request);
        return offerService.create(restaurantId, CurrentUser.requireRestaurantName(request), offerRequest);
    }

    @GetMapping
    public Page<OfferResponse> search(
            @RequestParam(required = false) String city,
            @RequestParam(required = false) Double lat,
            @RequestParam(required = false) Double lng,
            @RequestParam(required = false) Double radiusKm,
            @RequestParam(defaultValue = "ACTIVE") OfferStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return offerService.search(city, lat, lng, radiusKm, status, page, size);
    }

    @GetMapping("/mine")
    public List<OfferResponse> mine(HttpServletRequest request) {
        return offerService.mine(CurrentUser.requireRestaurantId(request));
    }

    @GetMapping("/{id}")
    public OfferResponse get(@PathVariable UUID id) {
        return offerService.get(id);
    }

    @PutMapping("/{id}")
    public OfferResponse update(
            @PathVariable UUID id,
            HttpServletRequest request,
            @Valid @RequestBody OfferRequest offerRequest) {
        return offerService.update(id, CurrentUser.requireRestaurantId(request), offerRequest);
    }

    @DeleteMapping("/{id}")
    public OfferResponse cancel(@PathVariable UUID id, HttpServletRequest request) {
        return offerService.cancel(id, CurrentUser.requireRestaurantId(request));
    }

    @PostMapping("/internal/{id}/decrement")
    public OfferResponse decrement(
            @PathVariable UUID id,
            @RequestParam @Min(1) int quantity) {
        return stockService.decrement(id, quantity);
    }

    @PostMapping("/internal/{id}/increment")
    public OfferResponse increment(
            @PathVariable UUID id,
            @RequestParam @Min(1) int quantity) {
        return stockService.increment(id, quantity);
    }
}
