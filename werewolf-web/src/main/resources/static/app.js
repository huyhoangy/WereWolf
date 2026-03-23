import { initializeApp } from "https://www.gstatic.com/firebasejs/10.8.0/firebase-app.js";
import { getDatabase, ref, onValue } from "https://www.gstatic.com/firebasejs/10.8.0/firebase-database.js";
import { getAuth, signInWithEmailAndPassword, createUserWithEmailAndPassword, onAuthStateChanged, signOut } from "https://www.gstatic.com/firebasejs/10.8.0/firebase-auth.js";

const firebaseConfig = {
    apiKey: "AIzaSyD3xMjRTSL03dSsVGeKwU2OaVUceC5Gy6I",
    authDomain: "werewolfgame-63210.firebaseapp.com",
    databaseURL: "https://werewolfgame-63210-default-rtdb.asia-southeast1.firebasedatabase.app",
    projectId: "werewolfgame-63210",
    storageBucket: "werewolfgame-63210.firebasestorage.app",
    messagingSenderId: "90488550255",
    appId: "1:90488550255:web:23d46312fe9a05fa9aae9a",
    measurementId: "G-190H02V2MS"
};
const app = initializeApp(firebaseConfig);
const db = getDatabase(app);
const auth = getAuth(app);

let myId = null;
let myName = null;
let myRole = "UNASSIGNED";
let amIAlive = true;
let currentRoomId = null;
let roomRef = null;
let playersRef = null;
let currentStatus = "WAITING";
let listenersAttached = false;
let witchPromptShown = false;
let currentPlayersData = null;

onAuthStateChanged(auth, (user) => {
    if (user) {
        myId = user.uid;
        myName = user.email.split('@')[0];
        if (!currentRoomId) {
            document.getElementById('auth-container').style.display = 'none';
            document.getElementById('lobby-container').style.display = 'block';
            document.getElementById('game-container').style.display = 'none';
            document.getElementById('lobbyName').innerText = myName;
        }
    } else {
        document.getElementById('auth-container').style.display = 'block';
        document.getElementById('lobby-container').style.display = 'none';
        document.getElementById('game-container').style.display = 'none';
    }
});

window.login = function () {
    const e = document.getElementById('email').value;
    const p = document.getElementById('password').value;
    signInWithEmailAndPassword(auth, e, p).catch(err => alert(err.message));
}

window.register = function () {
    const e = document.getElementById('email').value;
    const p = document.getElementById('password').value;
    createUserWithEmailAndPassword(auth, e, p).catch(err => alert("Lỗi đăng ký: " + err.message));
}

window.logout = function () {
    signOut(auth).then(() => location.reload());
}

window.createRoom = function () {
    const rId = Math.random().toString(36).substr(2, 5).toUpperCase();
    enterRoom(rId);
}

window.joinRoom = function () {
    const rId = document.getElementById('roomInput').value.trim().toUpperCase();
    if (!rId) return;
    enterRoom(rId);
}

window.startGame = function () {
    if (!currentRoomId) return;
    fetch(`/api/game/start?roomId=${currentRoomId}`)
        .catch(err => alert("Không thể bắt đầu: " + err));
}

window.backToLobby = function () {
    location.reload();
}

function enterRoom(rId) {
    currentRoomId = rId;
    document.getElementById('lobby-container').style.display = 'none';
    document.getElementById('game-container').style.display = 'block';
    document.getElementById('roomCodeDisplay').innerText = rId;

    fetch(`/api/action/join?roomId=${currentRoomId}&id=${myId}&name=${myName}`);

    if (!listenersAttached) {
        roomRef = ref(db, `rooms/${currentRoomId}`);
        playersRef = ref(db, `rooms/${currentRoomId}/players`);
        setupGameListeners();
        listenersAttached = true;
    }
}

window.sendChat = function (isWolf) {
    const inputId = isWolf ? 'wolfChatInput' : 'globalChatInput';
    const input = document.getElementById(inputId);
    const msg = input.value.trim();
    if (!msg || !currentRoomId) return;
    fetch(`/api/action/chat?roomId=${currentRoomId}&senderName=${myName}&msg=${encodeURIComponent(msg)}&isWolf=${isWolf}`)
        .then(() => input.value = "");
}

function setupGameListeners() {
    onValue(roomRef, (snapshot) => {
        const roomData = snapshot.val();
        if (roomData) {
            currentStatus = roomData.status || "WAITING";
            document.getElementById('status').innerText = "Trạng thái: " + currentStatus + (currentStatus === "GAME_OVER" ? " - " + roomData.winner : "");
            document.getElementById('timerDisplay').innerText = `⏱️ ${roomData.timer || 0}s`;

            if (roomData.lastNews) {
                document.getElementById('newsLog').innerText = roomData.lastNews;
            }
            if (currentPlayersData) {
                renderPlayers(currentPlayersData);
            }

            if (currentStatus !== "NIGHT_WITCH") {
                witchPromptShown = false;
            }

            if (currentStatus.startsWith("NIGHT")) {
                document.body.className = "theme-night";
            } else if (currentStatus === "DAY") {
                document.body.className = "theme-day";
            }
            
            if (currentStatus === "NIGHT_WITCH" && myRole === "WITCH" && !witchPromptShown) {
                witchPromptShown = true;
                fetch(`/api/action/witch-info?roomId=${currentRoomId}`)
                    .then(res => res.text())
                    .then(wolfKill => {
                        if (wolfKill === "EMPTY") {
                            alert("🧪 Bình giải đã cạn, bạn không biết Sói cắn ai đêm nay.");
                        } else if (wolfKill === "NONE") {
                            alert("🧪 Đêm nay Sói chưa chọn mục tiêu (hoặc cắn trượt).");
                        } else {
                            let targetName = wolfKill;
                            if (roomData.players && roomData.players[wolfKill]) {
                                targetName = roomData.players[wolfKill].name;
                            }
                            if (confirm(`🐺 Sói đã cắn [${targetName}] đêm nay!\nBạn có muốn dùng THUỐC GIẢI để cứu người này không?`)) {
                                fetch(`/api/action/witch-cast?roomId=${currentRoomId}&actionType=HEAL&targetId=${wolfKill}`)
                                    .then(() => alert("✨ Đã xài thuốc giải!"));
                            }
                        }
                    });
            }
        }
    });

    onValue(ref(db, `rooms/${currentRoomId}/chat`), (s) => {
        const log = document.getElementById('globalChatLog');
        log.innerHTML = Object.values(s.val() || {}).map(m => `<b>${m.sender}:</b> ${m.text}`).join("<br>");
        log.scrollTop = log.scrollHeight;
    });

    onValue(ref(db, `rooms/${currentRoomId}/wolfChat`), (s) => {
        const log = document.getElementById('wolfChatLog');
        log.innerHTML = Object.values(s.val() || {}).map(m => `<b>${m.sender}:</b> ${m.text}`).join("<br>");
        log.scrollTop = log.scrollHeight;
    });

    onValue(playersRef, (snapshot) => {
        currentPlayersData = snapshot.val();
        renderPlayers(currentPlayersData);
    });
}

function renderPlayers(data) {
        const list = document.getElementById('playerList');
        list.innerHTML = "";
        if (!data) return;

        if (data[myId]) {
            myRole = data[myId].role;
            amIAlive = data[myId].alive;
            if (myRole === "WEREWOLF") {
                document.getElementById('wolfChatBox').style.display = "block";
            } else {
                document.getElementById('wolfChatBox').style.display = "none";
            }
        }

        Object.values(data).forEach(p => {
            const card = document.createElement('div');
            card.className = 'player-card';

            let roleDisplay = "❓ Ẩn";
            let vnRole = p.role;
            if (vnRole === "VILLAGER") vnRole = "Dân Làng";
            if (vnRole === "WEREWOLF") vnRole = "Ma Sói";
            if (vnRole === "SEER") vnRole = "Tiên Tri";
            if (vnRole === "BODYGUARD") vnRole = "Bảo Vệ";
            if (vnRole === "WITCH") vnRole = "Phù Thủy";

            if (String(p.id) === String(myId)) {
                roleDisplay = "Vai trò của bạn: " + vnRole;
            } else if (currentStatus === "GAME_OVER") {
                roleDisplay = vnRole;
            } else if (myRole === "WEREWOLF" && p.role === "WEREWOLF") {
                roleDisplay = "🐺 Sói đồng bọn";
            }

            if (String(p.id) === String(myId)) {
                card.style.boxShadow = "0 0 10px yellow";
                card.style.border = "2px solid yellow";
            }
            if (!p.alive) card.style.opacity = "0.5";

            card.onclick = () => {
                if (currentStatus === "GAME_OVER") return alert("Game đã kết thúc!");
                if (!amIAlive) return alert("Bạn đã chết, không thể thao tác!");
                if (!p.alive) return alert("Người này đã chết!");

                if (currentStatus === "DAY") {
                    if (confirm(`Bạn muốn vote treo cổ ${p.name}?`)) {
                        fetch(`/api/action/vote?roomId=${currentRoomId}&voterId=${myId}&targetId=${p.id}`)
                            .then(() => alert(`Đã vote treo cổ ${p.name}`));
                    }
                } else if (currentStatus.startsWith("NIGHT")) {
                    if (currentStatus === "NIGHT_WOLF" && myRole === "WEREWOLF") {
                        if (confirm(`Sói muốn cắn ${p.name}?`)) fetch(`/api/action/wolf-kill?roomId=${currentRoomId}&targetId=${p.id}`);
                    } else if (currentStatus === "NIGHT_SEER" && myRole === "SEER") {
                        if (confirm(`Tiên tri muốn soi ${p.name}?`)) fetch(`/api/action/seer-check?roomId=${currentRoomId}&targetId=${p.id}`).then(r => r.text()).then(t => alert("Role: " + t));
                    } else if (currentStatus === "NIGHT_BODYGUARD" && myRole === "BODYGUARD") {
                        if (confirm(`Bảo vệ muốn cứu ${p.name}?`)) fetch(`/api/action/protect?roomId=${currentRoomId}&targetId=${p.id}`).then(r => r.text()).then(t => alert(t === "FAILED_CONSECUTIVE" ? "Không thể bảo vệ liên tiếp!" : "Đã tròng khiên chắn!"));
                    } else if (currentStatus === "NIGHT_WITCH" && myRole === "WITCH") {
                        if (confirm(`Phù thủy muốn ném THUỐC ĐỘC vào ${p.name}? (Chỉ dùng 1 lần)`)) {
                            fetch(`/api/action/witch-cast?roomId=${currentRoomId}&actionType=POISON&targetId=${p.id}`)
                                .then(() => alert("🧪 Đã ném bình độc!"));
                        }
                    } else {
                        alert("Không phải lượt của bạn! Vui lòng nhắm mắt.");
                    }
                }
            };

            card.innerHTML = `<b>${p.name}</b><br>${roleDisplay}<br>${p.alive ? '❤️ Sống' : '💀 Chết'}`;
            list.appendChild(card);
        });
}