package com.microgames.fallenempire.player;

import java.time.Instant;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PlayerAccountService {

    private final PlayerAccountRepository repository;

    public PlayerAccountService(PlayerAccountRepository repository) {
        this.repository = repository;
    }

    /** Crea el jugador la primera vez y actualiza nombre y último acceso en los siguientes. */
    @Transactional
    public void registerLogin(Long userId, String username) {
        PlayerAccount account = repository.findById(userId).orElseGet(() -> {
            PlayerAccount created = new PlayerAccount();
            created.setId(userId);
            return created;
        });
        account.setUsername(username);
        account.setLastLoginAt(Instant.now());
        repository.save(account);
    }
}
