package com.huyhoang.werewolf_web.service;

import com.google.firebase.database.DataSnapshot;
import org.springframework.stereotype.Service;

@Service
public class GameLogicService {
    
    public String checkWinCondition(DataSnapshot playersSnapshot) {
        int wolves = 0;
        int villagers = 0;

        for (DataSnapshot ds : playersSnapshot.getChildren()) {
            Boolean alive = ds.child("alive").getValue(Boolean.class);
            if (alive == null) {
                alive = ds.child("isAlive").getValue(Boolean.class);
            }
            if (alive != null && alive) {
                String role = ds.child("role").getValue(String.class);
                if ("WEREWOLF".equals(role)) {
                    wolves++;
                } else if (role != null && !role.equals("UNASSIGNED")) {
                    villagers++;
                }
            }
        }

        if (wolves > 0 && wolves >= villagers) return "WEREWOLVES_WIN";
        if (wolves == 0) return "VILLAGERS_WIN";
        return "NONE";
    }
}
