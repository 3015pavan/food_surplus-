package com.foodrescue.offer.service;

import com.foodrescue.offer.dto.OfferRequest;
import com.foodrescue.offer.dto.OfferResponse;
import com.foodrescue.offer.event.OfferCreatedPayload;
import com.foodrescue.offer.event.PendingEvent;
import com.foodrescue.offer.exception.ApiException;
import com.foodrescue.offer.model.Offer;
import com.foodrescue.offer.model.OfferStatus;
import com.foodrescue.offer.repository.OfferRepository;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OfferService {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private final OfferRepository offerRepository;
    private final OfferMapper offerMapper;
    private final ApplicationEventPublisher applicationEventPublisher;

    public OfferService(
            OfferRepository offerRepository,
            OfferMapper offerMapper,
            ApplicationEventPublisher applicationEventPublisher) {
        this.offerRepository = offerRepository;
        this.offerMapper = offerMapper;
        this.applicationEventPublisher = applicationEventPublisher;
    }

    @Transactional
    public OfferResponse create(UUID restaurantId, String restaurantName, OfferRequest request) {
        Offer offer = new Offer(
                restaurantId,
                restaurantName.trim(),
                request.title().trim(),
                clean(request.description()),
                request.originalPrice(),
                request.discountedPrice(),
                request.quantityAvailable(),
                request.pickupStart(),
                request.pickupEnd(),
                request.city().trim(),
                request.latitude(),
                request.longitude());
        Offer saved = offerRepository.save(offer);
        applicationEventPublisher.publishEvent(new PendingEvent(
                "offer.created",
                "OfferCreated",
                new OfferCreatedPayload(
                        saved.getId(),
                        saved.getRestaurantId(),
                        saved.getRestaurantName(),
                        saved.getTitle(),
                        saved.getCity(),
                        saved.getDiscountedPrice(),
                        saved.getQuantityAvailable(),
                        saved.getPickupStart(),
                        saved.getPickupEnd())));
        return offerMapper.toResponse(saved);
    }

    @Transactional(readOnly = true)
    public OfferResponse get(UUID id) {
        return offerRepository.findById(id)
                .map(offerMapper::toResponse)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offer not found"));
    }

    @Transactional(readOnly = true)
    public Page<OfferResponse> search(
            String city,
            Double latitude,
            Double longitude,
            Double radiusKm,
            OfferStatus status,
            int page,
            int size) {
        boolean hasCoordinates = latitude != null || longitude != null || radiusKm != null;
        if (hasCoordinates && (latitude == null || longitude == null || radiusKm == null)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "lat, lng, and radiusKm must be supplied together");
        }
        if (hasCoordinates
                && (latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180 || radiusKm <= 0)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Coordinates or radiusKm are out of range");
        }

        List<Offer> offers = city == null || city.isBlank()
                ? offerRepository.findAllByStatus(status)
                : offerRepository.findAllByStatusAndCityIgnoreCase(status, city.trim());
        List<OfferResponse> results = offers.stream()
                .map(offer -> hasCoordinates
                        ? offerMapper.toResponse(offer, distanceKm(latitude, longitude, offer.getLatitude(), offer.getLongitude()))
                        : offerMapper.toResponse(offer))
                .filter(offer -> !hasCoordinates || offer.distanceKm() <= radiusKm)
                .sorted(hasCoordinates
                        ? Comparator.comparing(OfferResponse::distanceKm)
                        : Comparator.comparing(OfferResponse::createdAt).reversed())
                .collect(Collectors.toList());
        int start = (int) Math.min((long) page * size, results.size());
        int end = Math.min(start + size, results.size());
        return new PageImpl<>(results.subList(start, end), PageRequest.of(page, size), results.size());
    }

    @Transactional(readOnly = true)
    public List<OfferResponse> mine(UUID restaurantId) {
        return offerRepository.findAllByRestaurantIdOrderByCreatedAtDesc(restaurantId).stream()
                .map(offerMapper::toResponse)
                .toList();
    }

    @Transactional
    public OfferResponse update(UUID id, UUID restaurantId, OfferRequest request) {
        Offer offer = ownedOffer(id, restaurantId);
        if (offer.getStatus() != OfferStatus.ACTIVE && offer.getStatus() != OfferStatus.SOLD_OUT) {
            throw new ApiException(HttpStatus.CONFLICT, "Only active offers can be updated");
        }
        offer.update(
                request.title().trim(),
                clean(request.description()),
                request.originalPrice(),
                request.discountedPrice(),
                request.quantityAvailable(),
                request.pickupStart(),
                request.pickupEnd(),
                request.city().trim(),
                request.latitude(),
                request.longitude());
        return offerMapper.toResponse(offer);
    }

    @Transactional
    public OfferResponse cancel(UUID id, UUID restaurantId) {
        Offer offer = ownedOffer(id, restaurantId);
        if (offer.getStatus() == OfferStatus.EXPIRED || offer.getStatus() == OfferStatus.CANCELLED) {
            throw new ApiException(HttpStatus.CONFLICT, "Offer can no longer be cancelled");
        }
        offer.cancel();
        return offerMapper.toResponse(offer);
    }

    @Transactional
    public int expireEndedOffers() {
        List<Offer> endedOffers = offerRepository.findAllByStatusAndPickupEndLessThanEqual(
                OfferStatus.ACTIVE,
                java.time.LocalDateTime.now());
        endedOffers.forEach(Offer::expire);
        offerRepository.saveAll(endedOffers);
        return endedOffers.size();
    }

    private Offer ownedOffer(UUID id, UUID restaurantId) {
        Offer offer = offerRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Offer not found"));
        if (!offer.getRestaurantId().equals(restaurantId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "You do not own this offer");
        }
        return offer;
    }

    private double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double latDelta = Math.toRadians(lat2 - lat1);
        double lonDelta = Math.toRadians(lon2 - lon1);
        double a = Math.sin(latDelta / 2) * Math.sin(latDelta / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(lonDelta / 2) * Math.sin(lonDelta / 2);
        a = Math.max(0, Math.min(1, a));
        return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    private String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
