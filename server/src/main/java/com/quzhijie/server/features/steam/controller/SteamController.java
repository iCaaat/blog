package com.quzhijie.server.features.steam.controller;

import com.quzhijie.server.features.steam.dto.SteamDtos;
import com.quzhijie.server.features.steam.service.SteamService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api/steam")
public class SteamController {
    private final SteamService steam;

    @GetMapping("/account")
    public SteamDtos.AccountOverview account() {
        return steam.getAccountOverview(false);
    }

    @PostMapping("/account/refresh")
    public SteamDtos.AccountOverview refreshAccount(HttpServletRequest http) {
        requireSteamHeader(http);
        return steam.getAccountOverview(true);
    }

    @GetMapping("/search")
    public SteamDtos.GameSearchResult search(@RequestParam(name = "q", defaultValue = "") String query,
                                             @RequestParam(name = "region", required = false) String region) {
        return steam.searchGames(query, region);
    }

    @GetMapping("/featured")
    public SteamDtos.FeaturedCatalog featured(@RequestParam(name = "region", required = false) String region,
                                              @RequestParam(name = "refresh", defaultValue = "false") boolean refresh) {
        return steam.getFeaturedGames(region, refresh);
    }

    @GetMapping("/apps/{appId}")
    public SteamDtos.GamePriceCard appDetail(@PathVariable long appId,
                                             @RequestParam(name = "region", required = false) String region) {
        return steam.getAppDetail(appId, region);
    }

    @GetMapping("/watchlist")
    public List<SteamDtos.WatchlistItemView> listWatchlist() {
        return steam.listWatchlist();
    }

    @PostMapping("/watchlist")
    public SteamDtos.WatchlistItemView addWatchlist(@Valid @RequestBody SteamDtos.AddWatchlistRequest request,
                                                    HttpServletRequest http) {
        requireSteamHeader(http);
        return steam.addWatchlist(request);
    }

    @PatchMapping("/watchlist/{appId}")
    public SteamDtos.WatchlistItemView updateWatchlist(@PathVariable long appId,
                                                       @Valid @RequestBody SteamDtos.UpdateWatchlistRequest request,
                                                       HttpServletRequest http) {
        requireSteamHeader(http);
        return steam.updateWatchlist(appId, request);
    }

    @DeleteMapping("/watchlist/{appId}")
    public ResponseEntity<Void> removeWatchlist(@PathVariable long appId, HttpServletRequest http) {
        requireSteamHeader(http);
        steam.removeWatchlist(appId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/watchlist/refresh")
    public SteamDtos.WatchlistRefreshResult refreshWatchlist(HttpServletRequest http) {
        requireSteamHeader(http);
        return steam.refreshWatchlist();
    }

    private static void requireSteamHeader(HttpServletRequest request) {
        if (!"1".equals(request.getHeader("X-Blog-Steam"))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "请求校验失败");
        }
    }
}
