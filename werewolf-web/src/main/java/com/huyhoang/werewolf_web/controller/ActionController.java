package com.huyhoang.werewolf_web.controller;

import com.huyhoang.werewolf_web.service.FirebaseService;
import com.huyhoang.werewolf_web.model.Player;
import com.huyhoang.werewolf_web.model.Role;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/action")
public class ActionController {

    @Autowired
    private FirebaseService firebaseService;

    @GetMapping("/join")
    public String join(@RequestParam String roomId, @RequestParam String id, @RequestParam String name) {
        Player p = new Player();
        p.setId(id);
        p.setName(name);
        p.setAlive(true);
        p.setRole(Role.UNASSIGNED);
        
        firebaseService.addPlayerToRoom(roomId, p);
        return "Joined";
    }

    @GetMapping("/wolf-kill")
    public String wolfKill(@RequestParam String roomId, @RequestParam String targetId) {
        firebaseService.recordAction(roomId, "wolfKill", targetId); 
        return "Sói đã chọn mục tiêu.";
    }

    @GetMapping("/protect")
    public String protect(@RequestParam String roomId, @RequestParam String targetId) {
        return firebaseService.recordProtectAction(roomId, targetId);
    }

    @GetMapping("/seer-check")
    public String seerCheck(@RequestParam String roomId, @RequestParam String targetId) {
        return firebaseService.getPlayerRole(roomId, targetId);
    }

    @GetMapping("/vote")
    public String vote(@RequestParam String roomId, @RequestParam String voterId, @RequestParam String targetId) {
        firebaseService.recordVote(roomId, voterId, targetId);
        return "Đã ghi nhận phiếu bầu.";
    }

    @GetMapping("/witch-info")
    public String witchInfo(@RequestParam String roomId) {
        return firebaseService.getWitchInfo(roomId);
    }

    @GetMapping("/witch-cast")
    public String witchCast(@RequestParam String roomId, @RequestParam String actionType, @RequestParam String targetId) {
        return firebaseService.castWitchPotion(roomId, actionType, targetId);
    }

    @GetMapping("/chat")
    public String chat(@RequestParam String roomId, @RequestParam String senderName, @RequestParam String msg, @RequestParam(defaultValue = "false") boolean isWolf) {
        firebaseService.sendChatMessage(roomId, senderName, msg, isWolf);
        return "Đã gửi tin nhắn.";
    }
}