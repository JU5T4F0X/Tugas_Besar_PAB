-- ============================================================================
-- Skema Database & Data Awal (Seed) MySQL: Aplikasi Skoring Mahjongyuks (HKOS)
-- Konteks: Tugas Besar Pengembangan Aplikasi Bergerak
-- Akun Demo Default (Password semua akun: password123):
--   1. Admin : admin@mahjongyuks.id  (role: admin)
--   2. User  : hendra@mahjongyuks.id (role: user)
--   3. User  : meilin@mahjongyuks.id (role: user)
-- ============================================================================

CREATE DATABASE IF NOT EXISTS pab_skoring_mahjongyuks
  CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE pab_skoring_mahjongyuks;

SET FOREIGN_KEY_CHECKS = 0;
DROP TABLE IF EXISTS revoked_tokens;
DROP TABLE IF EXISTS match_scores;
DROP TABLE IF EXISTS matches;
DROP TABLE IF EXISTS players;
DROP TABLE IF EXISTS events;
DROP TABLE IF EXISTS users;
SET FOREIGN_KEY_CHECKS = 1;

-- ----------------------------------------------------------------------------
-- 1. Tabel users (Admin & Registered User)
-- ----------------------------------------------------------------------------
CREATE TABLE users (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(160) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    role ENUM('admin', 'user') NOT NULL DEFAULT 'user',
    avatar_url VARCHAR(255) DEFAULT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 2. Tabel events (Jadwal Turnamen / Pertandingan)
-- ----------------------------------------------------------------------------
CREATE TABLE events (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    created_by BIGINT UNSIGNED NOT NULL,
    title VARCHAR(180) NOT NULL,
    event_date VARCHAR(100) NOT NULL,
    location VARCHAR(180) NOT NULL,
    banner_url VARCHAR(255) DEFAULT NULL,
    min_fan INT NOT NULL DEFAULT 3,
    max_fan INT NOT NULL DEFAULT 10,
    status ENUM('upcoming', 'ongoing', 'finished') NOT NULL DEFAULT 'upcoming',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_events_created_by
        FOREIGN KEY (created_by) REFERENCES users(id)
        ON DELETE RESTRICT ON UPDATE CASCADE,
    INDEX idx_events_status (status),
    INDEX idx_events_search (title, location)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 3. Tabel players (Peserta & Pembagian Meja 4 Kursi Mata Angin)
-- ----------------------------------------------------------------------------
CREATE TABLE players (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    event_id BIGINT UNSIGNED NOT NULL,
    user_id BIGINT UNSIGNED DEFAULT NULL,
    player_name VARCHAR(120) NOT NULL,
    table_number INT NOT NULL,
    seat_wind ENUM('East', 'South', 'West', 'North') NOT NULL,
    total_score INT NOT NULL DEFAULT 0,
    CONSTRAINT fk_players_event
        FOREIGN KEY (event_id) REFERENCES events(id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_players_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    UNIQUE KEY uq_event_table_seat (event_id, table_number, seat_wind),
    UNIQUE KEY uq_event_player_name (event_id, player_name),
    INDEX idx_players_leaderboard (event_id, total_score)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 4. Tabel matches (Ronde Pertandingan pada Meja)
-- ----------------------------------------------------------------------------
CREATE TABLE matches (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    event_id BIGINT UNSIGNED NOT NULL,
    table_number INT NOT NULL,
    round_number INT NOT NULL,
    wind_round ENUM('East', 'South', 'West', 'North') NOT NULL DEFAULT 'East',
    status ENUM('completed', 'cancelled') NOT NULL DEFAULT 'completed',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_matches_event
        FOREIGN KEY (event_id) REFERENCES events(id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    INDEX idx_matches_event_table (event_id, table_number)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 5. Tabel match_scores (Detail Skor Hasil Ronde Mahjong Hong Kong Style)
-- ----------------------------------------------------------------------------
CREATE TABLE match_scores (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    match_id BIGINT UNSIGNED NOT NULL,
    winner_player_id BIGINT UNSIGNED DEFAULT NULL,
    discarder_player_id BIGINT UNSIGNED DEFAULT NULL,
    win_type ENUM('zimo', 'discard', 'draw') NOT NULL,
    fan_count INT NOT NULL DEFAULT 0,
    points_delta INT NOT NULL DEFAULT 0,
    loser_payment_each INT NOT NULL DEFAULT 0,
    opponent_ids_json TEXT DEFAULT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_scores_match
        FOREIGN KEY (match_id) REFERENCES matches(id)
        ON DELETE CASCADE ON UPDATE CASCADE,
    CONSTRAINT fk_scores_winner
        FOREIGN KEY (winner_player_id) REFERENCES players(id)
        ON DELETE SET NULL ON UPDATE CASCADE,
    CONSTRAINT fk_scores_discarder
        FOREIGN KEY (discarder_player_id) REFERENCES players(id)
        ON DELETE SET NULL ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ----------------------------------------------------------------------------
-- 6. Tabel Pendukung Keamanan: revoked_tokens (Revokasi Bearer JWT saat Logout)
-- ----------------------------------------------------------------------------
CREATE TABLE revoked_tokens (
    id BIGINT UNSIGNED AUTO_INCREMENT PRIMARY KEY,
    token VARCHAR(512) NOT NULL UNIQUE,
    revoked_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ============================================================================
-- DATA AWAL (SEEDER)
-- Password hash bcrypt di bawah berasal dari plaintext: password123
-- ============================================================================

INSERT INTO users (id, name, email, password_hash, role, avatar_url) VALUES
(1, 'Panitia Mahjongyuks', 'admin@mahjongyuks.id', '$2a$10$AdonnOwkx8TcywZ/.6TwieE4XBbuLEPb1SAzChdxWK2pX56taCtcS', 'admin', NULL),
(2, 'Hendra Tan', 'hendra@mahjongyuks.id', '$2a$10$AdonnOwkx8TcywZ/.6TwieE4XBbuLEPb1SAzChdxWK2pX56taCtcS', 'user', NULL),
(3, 'Meilin Zhou', 'meilin@mahjongyuks.id', '$2a$10$AdonnOwkx8TcywZ/.6TwieE4XBbuLEPb1SAzChdxWK2pX56taCtcS', 'user', NULL),
(4, 'Kevin Wijaya', 'kevin@mahjongyuks.id', '$2a$10$AdonnOwkx8TcywZ/.6TwieE4XBbuLEPb1SAzChdxWK2pX56taCtcS', 'user', NULL);

INSERT INTO events (id, created_by, title, event_date, location, banner_url, min_fan, max_fan, status) VALUES
(1, 1, 'Turnamen Akhir Tahun HKOS', '20 Des 2026', 'Mahjongyuks Club, Bandung', NULL, 3, 10, 'ongoing'),
(2, 1, 'Sparring Komunitas Minggu Sore', '27 Des 2026', 'Ruang Jade Lt. 2, Dago', NULL, 3, 8, 'upcoming'),
(3, 1, 'Kualifikasi Musim Gugur', '30 Nov 2026', 'Mahjongyuks Club, Bandung', NULL, 3, 10, 'finished');

INSERT INTO players (id, event_id, user_id, player_name, table_number, seat_wind, total_score) VALUES
(1, 1, 2, 'Hendra Tan', 1, 'East', 24),
(2, 1, 3, 'Meilin Zhou', 1, 'South', 24),
(3, 1, NULL, 'Arif Pratama', 1, 'West', -8),
(4, 1, NULL, 'Sinta Halim', 1, 'North', -40),
(5, 1, 4, 'Kevin Wijaya', 2, 'East', -32),
(6, 1, NULL, 'Nadia Kusuma', 2, 'South', 96),
(7, 1, NULL, 'Rizky Saputra', 2, 'West', -32),
(8, 1, NULL, 'Clara Gunawan', 2, 'North', -32),
(9, 2, NULL, 'Daniel Lim', 1, 'East', 0);

INSERT INTO matches (id, event_id, table_number, round_number, wind_round, status) VALUES
(1, 1, 1, 1, 'East', 'completed'),
(2, 1, 1, 2, 'East', 'completed'),
(3, 1, 2, 1, 'East', 'completed');

INSERT INTO match_scores (id, match_id, winner_player_id, discarder_player_id, win_type, fan_count, points_delta, loser_payment_each, opponent_ids_json) VALUES
(1, 1, 1, NULL, 'zimo', 3, 24, 8, '[2,3,4]'),
(2, 2, 2, 4, 'discard', 4, 32, 32, '[4]'),
(3, 3, 6, NULL, 'zimo', 5, 96, 32, '[5,7,8]');
