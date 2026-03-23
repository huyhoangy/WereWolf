package com.huyhoang.werewolf_web.model;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data // Tự động tạo Getter, Setter nhờ thư viện Lombok
@NoArgsConstructor // Tạo hàm khởi tạo không tham số
@AllArgsConstructor // Tạo hàm khởi tạo có đầy đủ tham số
public class Player {
    private String id;        // ID duy nhất của người chơi
    private String name;      // Tên hiển thị
    private Role role = Role.UNASSIGNED; // Mặc định là chưa có vai
    private boolean isAlive = true;      // Trạng thái sống/chết
    private String votedFor;             // ID của người mà người này đang vote
}