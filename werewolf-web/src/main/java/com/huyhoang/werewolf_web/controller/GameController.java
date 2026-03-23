package com.huyhoang.werewolf_web.controller;

import com.huyhoang.werewolf_web.model.Player;
import com.huyhoang.werewolf_web.model.Role;
import com.huyhoang.werewolf_web.service.FirebaseService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/game")
public class GameController {

    @Autowired
    private FirebaseService firebaseService;

    @GetMapping("/test-add")
    public String testAddPlayer(@RequestParam(defaultValue = "room1") String roomId) {
        String randomId = UUID.randomUUID().toString().substring(0, 5);
        Player newPlayer = new Player();
        newPlayer.setId(randomId);
        newPlayer.setName("HuyHoang_" + randomId);

        firebaseService.addPlayerToRoom(roomId, newPlayer);

        return "Đã gửi yêu cầu thêm người chơi " + newPlayer.getName() + " vào phòng " + roomId;
    }

    @GetMapping("/start")
    public String startGame(@RequestParam String roomId) {
        firebaseService.startGame(roomId);
        return "Game ON in room " + roomId + "! Da chia vai tro va bat dau dem nguoc 30s.";
    }

    @GetMapping("/join")
    public String joinGame(@RequestParam String roomId, @RequestParam String id, @RequestParam String name) {
        Player newPlayer = new Player();
        newPlayer.setId(id);
        newPlayer.setName(name);
        newPlayer.setAlive(true);
        newPlayer.setRole(Role.UNASSIGNED);
        firebaseService.addPlayerToRoom(roomId, newPlayer);
        return "Welcome " + name + " to room " + roomId;
    }
}