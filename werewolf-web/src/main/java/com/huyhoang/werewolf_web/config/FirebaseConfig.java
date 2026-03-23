package com.huyhoang.werewolf_web.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import jakarta.annotation.PostConstruct;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource; // Thêm import này

import java.io.InputStream; // Đổi từ FileInputStream sang InputStream
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

@Configuration
public class FirebaseConfig {

    @PostConstruct
    public void initializeFirebase() {
        try {
            InputStream serviceAccount;
            String firebaseCreds = System.getenv("FIREBASE_CREDENTIALS");
            
            if (firebaseCreds != null && !firebaseCreds.trim().isEmpty()) {
                // Đọc từ biến môi trường (trên Server Render)
                serviceAccount = new ByteArrayInputStream(firebaseCreds.getBytes(StandardCharsets.UTF_8));
            } else {
                // Đọc từ file cục bộ (khi Code ở máy tính)
                ClassPathResource resource = new ClassPathResource("serviceAccountKey.json");
                serviceAccount = resource.getInputStream();
            }

            FirebaseOptions options = FirebaseOptions.builder()
                .setCredentials(GoogleCredentials.fromStream(serviceAccount))
                .setDatabaseUrl("https://werewolfgame-63210-default-rtdb.asia-southeast1.firebasedatabase.app")
                .build();

            if (FirebaseApp.getApps().isEmpty()) {
                FirebaseApp.initializeApp(options);
            }
            
            System.out.println("------------------------------------------");
            System.out.println(">>> Ket noi Firebase thanh cong qua ClassPath <<<");
            System.out.println("------------------------------------------");
            
        } catch (IOException e) {
            System.err.println(">>> Loi ket noi Firebase: " + e.getMessage());
            // In thêm lỗi để biết chính xác nó đang tìm ở đâu nếu vẫn lỗi
            e.printStackTrace(); 
        }
    }
}