package com.huyhoang.werewolf_web.service;

import com.google.firebase.database.*;
import com.huyhoang.werewolf_web.model.Player;
import com.huyhoang.werewolf_web.model.Role;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.stereotype.Service;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class FirebaseService {

    @Autowired
    @Lazy
    private GameLogicService gameLogicService;

    private Map<String, Timer> roomTimers = new ConcurrentHashMap<>();

    // Thêm người chơi mới
    public void addPlayerToRoom(String roomId, Player player) {
        DatabaseReference dbRef = FirebaseDatabase.getInstance()
                .getReference("rooms").child(roomId).child("players").child(player.getId());
        dbRef.setValueAsync(player);
    }

    // Bắt đầu game & Chia bài
    public void startGame(String roomId) {
        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);
        roomRef.child("players").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                List<String> ids = new ArrayList<>();
                for (DataSnapshot ds : snapshot.getChildren()) ids.add(ds.getKey());

                if (ids.size() < 2) return; // Cho test với >=2 user

                List<Role> roles = new ArrayList<>(Arrays.asList(Role.WEREWOLF, Role.SEER, Role.BODYGUARD, Role.WITCH));
                while (roles.size() < ids.size()) roles.add(Role.VILLAGER);

                Collections.shuffle(ids);
                Collections.shuffle(roles);

                for (int i = 0; i < ids.size(); i++) {
                    roomRef.child("players").child(ids.get(i)).child("role").setValueAsync(roles.get(i));
                    roomRef.child("players").child(ids.get(i)).child("alive").setValueAsync(true);
                }
                
                roomRef.child("actions").removeValueAsync();
                roomRef.child("votes").removeValueAsync();
                roomRef.child("winner").removeValueAsync();
                
                roomRef.child("witchPotions").child("heal").setValueAsync(true);
                roomRef.child("witchPotions").child("poison").setValueAsync(true);

                // Bắt đầu lượt Night Bodyguard
                startBodyguardPhase(roomId);
            }
            @Override
            public void onCancelled(DatabaseError error) {}
        });
    }

    private void startBodyguardPhase(String roomId) {
        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);
        roomRef.child("status").setValueAsync("NIGHT_BODYGUARD");
        roomRef.child("lastNews").setValueAsync("🛡️ Bảo vệ thức giấc. Những người khác nhắm mắt...");
        startTimer(roomId, 30, "NIGHT_BODYGUARD");
    }

    private void startSeerPhase(String roomId) {
        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);
        roomRef.child("status").setValueAsync("NIGHT_SEER");
        roomRef.child("lastNews").setValueAsync("👁️ Tiên tri thức giấc...");
        startTimer(roomId, 30, "NIGHT_SEER");
    }

    private void startWolfPhase(String roomId) {
        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);
        roomRef.child("status").setValueAsync("NIGHT_WOLF");
        roomRef.child("lastNews").setValueAsync("🐺 Sói thức giấc chọn mồi...");
        startTimer(roomId, 30, "NIGHT_WOLF");
    }

    private void startWitchPhase(String roomId) {
        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);
        roomRef.child("status").setValueAsync("NIGHT_WITCH");
        roomRef.child("lastNews").setValueAsync("🧙‍♀️ Phù thủy thức giấc chuẩn bị bình thuốc...");
        startTimer(roomId, 20, "NIGHT_WITCH");
    }

    public String recordProtectAction(String roomId, String targetId) {
        CompletableFuture<String> future = new CompletableFuture<>();
        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);

        roomRef.child("lastProtectedId").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                String lastId = snapshot.getValue(String.class);
                if (targetId.equals(lastId)) {
                    future.complete("FAILED_CONSECUTIVE");
                } else {
                    roomRef.child("actions").child("guardProtect").setValueAsync(targetId);
                    future.complete("SUCCESS");
                }
            }
            @Override
            public void onCancelled(DatabaseError error) { future.complete("ERROR"); }
        });

        try { return future.get(5, TimeUnit.SECONDS); } 
        catch (Exception e) { return "ERROR"; }
    }

    public void processNightEnd(String roomId) {
        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);
        roomRef.child("actions").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                String killedId = snapshot.child("wolfKill").getValue(String.class);
                String protectedId = snapshot.child("guardProtect").getValue(String.class);
                String witchHealed = snapshot.child("witchHeal").getValue(String.class);
                String witchPoisoned = snapshot.child("witchPoison").getValue(String.class);
                
                roomRef.child("lastProtectedId").setValueAsync(protectedId);

                List<String> diedTonight = new ArrayList<>();

                // Sói cắn -> kiểm tra xem có được Bảo vệ hay Phù thủy cứu không
                if (killedId != null) {
                    boolean isProtected = killedId.equals(protectedId);
                    boolean isHealed = killedId.equals(witchHealed);
                    if (!isProtected && !isHealed) {
                        diedTonight.add(killedId);
                    }
                }

                // Phù thủy dùng thuốc độc -> Nạn nhân chết chắc
                if (witchPoisoned != null && !diedTonight.contains(witchPoisoned)) {
                    diedTonight.add(witchPoisoned);
                }

                if (!diedTonight.isEmpty()) {
                    for (String deadId : diedTonight) {
                        roomRef.child("players").child(deadId).child("alive").setValueAsync(false);
                        roomRef.child("players").child(deadId).child("isAlive").setValueAsync(null);
                    }
                    roomRef.child("lastNews").setValueAsync("Chia buồn, đêm qua có người chết: " + String.join(", ", diedTonight));
                } else {
                    roomRef.child("lastNews").setValueAsync("Một đêm yên bình, không ai bị thương.");
                }
                
                roomRef.child("actions").removeValueAsync();
                checkWinAndTransition(roomId, false);
            }
            @Override
            public void onCancelled(DatabaseError error) {}
        });
    }

    public void processDayEnd(String roomId) {
        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);
        roomRef.child("votes").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                Map<String, Integer> voteCount = new HashMap<>();
                for (DataSnapshot ds : snapshot.getChildren()) {
                    String target = ds.getValue(String.class);
                    if (target != null) {
                        voteCount.put(target, voteCount.getOrDefault(target, 0) + 1);
                    }
                }
                
                if (!voteCount.isEmpty()) {
                    String highestVoted = Collections.max(voteCount.entrySet(), Map.Entry.comparingByValue()).getKey();
                    roomRef.child("players").child(highestVoted).child("alive").setValueAsync(false);
                    roomRef.child("players").child(highestVoted).child("isAlive").setValueAsync(null);
                    roomRef.child("lastNews").setValueAsync("Dân làng đã biểu quyết treo cổ: " + highestVoted);
                } else {
                    roomRef.child("lastNews").setValueAsync("Không có ai bị treo cổ hôm nay.");
                }
                roomRef.child("votes").removeValueAsync();

                checkWinAndTransition(roomId, true);
            }
            @Override
            public void onCancelled(DatabaseError error) {}
        });
    }

    private void checkWinAndTransition(String roomId, boolean isNightTransitioning) {
        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);
        roomRef.child("players").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot playersSnapshot) {
                String winner = gameLogicService.checkWinCondition(playersSnapshot);
                if (!"NONE".equals(winner)) {
                    roomRef.child("status").setValueAsync("GAME_OVER");
                    roomRef.child("winner").setValueAsync(winner);
                    roomRef.child("lastNews").setValueAsync(winner.equals("WEREWOLVES_WIN") ? "GAME OVER: Sói thắng!" : "GAME OVER: Dân làng thắng!");
                } else {
                    if (isNightTransitioning) {
                        // Trở lại đêm -> bắt đầu vòng mới
                        startBodyguardPhase(roomId);
                    } else {
                        // Sáng rồi -> Vote
                        roomRef.child("status").setValueAsync("DAY");
                        roomRef.child("lastNews").setValueAsync("Trời sáng! Dân làng có 120s để thảo luận và vote...");
                        startTimer(roomId, 120, "DAY");
                    }
                }
            }
            @Override
            public void onCancelled(DatabaseError error) {}
        });
    }

    public String getPlayerRole(String roomId, String playerId) {
        CompletableFuture<String> future = new CompletableFuture<>();
        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("rooms")
                .child(roomId).child("players").child(playerId).child("role");

        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                future.complete(snapshot.exists() ? snapshot.getValue(String.class) : "UNKNOWN");
            }
            @Override
            public void onCancelled(DatabaseError error) { future.complete("ERROR"); }
        });
        try { return future.get(5, TimeUnit.SECONDS); } 
        catch (Exception e) { return "ERROR"; }
    }

    public void startTimer(String roomId, int seconds, String phase) {
        Timer oldTimer = roomTimers.get(roomId);
        if (oldTimer != null) oldTimer.cancel();

        Timer timer = new Timer();
        roomTimers.put(roomId, timer);

        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);
        timer.scheduleAtFixedRate(new TimerTask() {
            int remaining = seconds;
            @Override
            public void run() {
                if (remaining >= 0) {
                    roomRef.child("timer").setValueAsync(remaining--);
                } else {
                    if ("NIGHT_BODYGUARD".equals(phase)) {
                        startSeerPhase(roomId);
                    } else if ("NIGHT_SEER".equals(phase)) {
                        startWolfPhase(roomId);
                    } else if ("NIGHT_WOLF".equals(phase)) {
                        startWitchPhase(roomId);
                    } else if ("NIGHT_WITCH".equals(phase)) {
                        processNightEnd(roomId);
                    } else if ("DAY".equals(phase)) {
                        processDayEnd(roomId);
                    }
                    roomTimers.remove(roomId);
                    this.cancel();
                }
            }
        }, 0, 1000);
    }

    public void cancelTimer(String roomId) {
        Timer t = roomTimers.remove(roomId);
        if (t != null) t.cancel();
    }

    public String getWitchInfo(String roomId) {
        CompletableFuture<String> future = new CompletableFuture<>();
        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);
        
        roomRef.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                Boolean hasHeal = snapshot.child("witchPotions").child("heal").getValue(Boolean.class);
                if (Boolean.TRUE.equals(hasHeal)) {
                    String wolfKill = snapshot.child("actions").child("wolfKill").getValue(String.class);
                    future.complete(wolfKill != null ? wolfKill : "NONE");
                } else {
                    future.complete("EMPTY");
                }
            }
            @Override
            public void onCancelled(DatabaseError error) { future.complete("ERROR"); }
        });
        
        try { return future.get(5, TimeUnit.SECONDS); } 
        catch (Exception e) { return "ERROR"; }
    }

    public String castWitchPotion(String roomId, String actionType, String targetId) {
        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);
        if ("HEAL".equals(actionType)) {
            roomRef.child("witchPotions").child("heal").setValueAsync(false);
            roomRef.child("actions").child("witchHeal").setValueAsync(targetId);
        } else if ("POISON".equals(actionType)) {
            roomRef.child("witchPotions").child("poison").setValueAsync(false);
            if (targetId != null && !targetId.equals("NONE")) {
                roomRef.child("actions").child("witchPoison").setValueAsync(targetId);
            }
        }
        return "SUCCESS";
    }

    public void recordAction(String roomId, String actionType, String targetId) {
        FirebaseDatabase.getInstance().getReference("rooms").child(roomId)
                .child("actions").child(actionType).setValueAsync(targetId);
    }
    
    public void recordVote(String roomId, String voterId, String targetId) {
        DatabaseReference roomRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId);
        roomRef.child("votes").child(voterId).setValueAsync(targetId);

        // Check if all alive players have voted
        roomRef.child("players").addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                long tempAliveCount = 0;
                for (DataSnapshot ds : snapshot.getChildren()) {
                    Boolean isAlive = ds.child("alive").getValue(Boolean.class);
                    if (Boolean.TRUE.equals(isAlive)) tempAliveCount++;
                }
                final long aliveCount = tempAliveCount;

                roomRef.child("votes").addListenerForSingleValueEvent(new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot votesSnapshot) {
                        if (votesSnapshot.getChildrenCount() >= aliveCount) {
                            cancelTimer(roomId); // Dừng timer ngay lập tức
                            processDayEnd(roomId); // Xử lý treo cổ ngay
                        }
                    }
                    @Override
                    public void onCancelled(DatabaseError error) {}
                });
            }
            @Override
            public void onCancelled(DatabaseError error) {}
        });
    }

    public void sendChatMessage(String roomId, String senderName, String message, boolean isWolf) {
        String path = isWolf ? "wolfChat" : "chat";
        DatabaseReference chatRef = FirebaseDatabase.getInstance().getReference("rooms").child(roomId).child(path).push();
        Map<String, String> msgData = new HashMap<>();
        msgData.put("sender", senderName);
        msgData.put("text", message);
        chatRef.setValueAsync(msgData);
    }
}