package com.foodrescue.user.controller;

import com.foodrescue.user.config.CurrentUser;
import com.foodrescue.user.dto.UpdateProfileRequest;
import com.foodrescue.user.dto.UserSummary;
import com.foodrescue.user.service.AccountService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final AccountService accountService;

    public UserController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping("/me")
    public UserSummary me(HttpServletRequest request) {
        return accountService.getById(CurrentUser.requireId(request));
    }

    @PutMapping("/me")
    public UserSummary updateMe(
            HttpServletRequest request,
            @Valid @RequestBody UpdateProfileRequest update) {
        return accountService.updateProfile(CurrentUser.requireId(request), update);
    }

    @GetMapping("/internal/{id}")
    public UserSummary internalLookup(@PathVariable UUID id) {
        return accountService.getById(id);
    }
}
