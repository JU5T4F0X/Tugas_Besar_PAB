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
    start_time VARCHAR(10) NOT NULL DEFAULT '13:00',
    end_time VARCHAR(10) NOT NULL DEFAULT '16:00',
    total_tables INT NOT NULL DEFAULT 1,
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
    winning_hands VARCHAR(512) DEFAULT NULL,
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

-- Tabel events, players, matches, dan match_scores sengaja dibiarkan kosong
-- agar seluruh jadwal, pembagian meja, dan skor ronde diinput murni oleh Admin melalui aplikasi.
