package com.foodrescue.reservation.controller;

import com.foodrescue.reservation.config.CurrentUser;
import com.foodrescue.reservation.config.CurrentUser.Actor;
import com.foodrescue.reservation.dto.CollectRequest;
import com.foodrescue.reservation.dto.CreateReservationRequest;
import com.foodrescue.reservation.dto.ReservationResponse;
import com.foodrescue.reservation.service.ReservationService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reservations")
public class ReservationController {

    private final ReservationService reservationService;

    public ReservationController(ReservationService reservationService) {
        this.reservationService = reservationService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReservationResponse create(
            HttpServletRequest request,
            @Valid @RequestBody CreateReservationRequest reservationRequest) {
        Actor actor = CurrentUser.requireActor(request, "CUSTOMER");
        return reservationService.create(actor.id(), actor.name(), reservationRequest);
    }

    @GetMapping("/mine")
    public List<ReservationResponse> mine(HttpServletRequest request) {
        Actor actor = CurrentUser.requireActor(request, "CUSTOMER");
        return reservationService.mine(actor.id());
    }

    @GetMapping("/restaurant")
    public List<ReservationResponse> forRestaurant(HttpServletRequest request) {
        Actor actor = CurrentUser.requireActor(request, "RESTAURANT");
        return reservationService.forRestaurant(actor.id());
    }

    @PostMapping("/{id}/cancel")
    public ReservationResponse cancel(@PathVariable UUID id, HttpServletRequest request) {
        Actor actor = CurrentUser.requireActor(request, "CUSTOMER");
        return reservationService.cancel(id, actor.id());
    }

    @PostMapping("/{id}/collect")
    public ReservationResponse collect(
            @PathVariable UUID id,
            HttpServletRequest request,
            @Valid @RequestBody CollectRequest collectRequest) {
        Actor actor = CurrentUser.requireActor(request, "RESTAURANT");
        return reservationService.collect(id, actor.id(), collectRequest);
    }
}
