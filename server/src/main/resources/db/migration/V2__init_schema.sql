CREATE EXTENSION IF NOT EXISTS postgis;

-- Користувачі (Учасник 1)
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(120) NOT NULL,
    email VARCHAR(255) NOT NULL UNIQUE,
    password_hash VARCHAR(255) NOT NULL,
    salt VARCHAR(64) NOT NULL,
    created_at BIGINT NOT NULL
);

-- Збережені місця (Учасник 1)
CREATE TABLE IF NOT EXISTS saved_places (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(255) NOT NULL,
    address TEXT NOT NULL DEFAULT '',
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    category VARCHAR(32) NOT NULL DEFAULT 'OTHER',
    note TEXT,
    created_at BIGINT NOT NULL,
    CONSTRAINT uq_saved_places_user_coords UNIQUE (user_id, latitude, longitude)
);
CREATE INDEX IF NOT EXISTS idx_saved_places_user_created ON saved_places (user_id, created_at DESC);

-- Історія пошуку (Учасник 1)
CREATE TABLE IF NOT EXISTS search_history (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    query VARCHAR(255) NOT NULL,
    place_name VARCHAR(255) NOT NULL,
    address TEXT NOT NULL DEFAULT '',
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    searched_at BIGINT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_search_history_user_time ON search_history (user_id, searched_at DESC);

-- Користувацькі точки інтересу POI з PostGIS-точкою (Учасник 2)
CREATE TABLE IF NOT EXISTS pois (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    type VARCHAR(32) NOT NULL DEFAULT 'OTHER',
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    location GEOGRAPHY(POINT, 4326) NOT NULL,
    address TEXT NOT NULL DEFAULT '',
    description TEXT NOT NULL DEFAULT '',
    author_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    updated_at BIGINT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_pois_location_gist ON pois USING GIST (location);
CREATE INDEX IF NOT EXISTS idx_pois_lat_lon ON pois (latitude, longitude);

-- Дорожні попередження з PostGIS-точкою (Учасник 2)
CREATE TABLE IF NOT EXISTS alerts (
    id VARCHAR(64) PRIMARY KEY,
    type VARCHAR(32) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    location GEOGRAPHY(POINT, 4326) NOT NULL,
    description TEXT NOT NULL,
    author_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    timestamp BIGINT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_alerts_location_gist ON alerts USING GIST (location);
CREATE INDEX IF NOT EXISTS idx_alerts_timestamp ON alerts (timestamp DESC);

-- Маршрути користувачів з геометрією PostGIS і маневрами у JSONB (Учасник 3)
CREATE TABLE IF NOT EXISTS routes (
    id VARCHAR(64) PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    start_name VARCHAR(255) NOT NULL,
    end_name VARCHAR(255) NOT NULL,
    start_lat DOUBLE PRECISION NOT NULL,
    start_lng DOUBLE PRECISION NOT NULL,
    end_lat DOUBLE PRECISION NOT NULL,
    end_lng DOUBLE PRECISION NOT NULL,
    transport_mode VARCHAR(32) NOT NULL,
    distance_metres INTEGER NOT NULL,
    duration_seconds INTEGER NOT NULL,
    route_geom GEOGRAPHY(LINESTRING, 4326),
    polyline_json JSONB NOT NULL,
    maneuvers_json JSONB NOT NULL,
    is_favorite BOOLEAN NOT NULL DEFAULT FALSE,
    timestamp BIGINT NOT NULL
);
CREATE INDEX IF NOT EXISTS idx_routes_user_time ON routes (user_id, timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_routes_geom_gist ON routes USING GIST (route_geom);

-- Мережа громадського транспорту (Учасник 3)
CREATE TABLE IF NOT EXISTS transit_lines (
    id VARCHAR(32) PRIMARY KEY,
    short_name VARCHAR(64) NOT NULL,
    name VARCHAR(255) NOT NULL,
    vehicle_type VARCHAR(32) NOT NULL,
    avg_speed_mps DOUBLE PRECISION NOT NULL,
    headway_seconds INTEGER NOT NULL
);

CREATE TABLE IF NOT EXISTS transit_stops (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    latitude DOUBLE PRECISION NOT NULL,
    longitude DOUBLE PRECISION NOT NULL,
    location GEOGRAPHY(POINT, 4326) NOT NULL,
    transfer_group VARCHAR(64)
);
CREATE INDEX IF NOT EXISTS idx_transit_stops_location_gist ON transit_stops USING GIST (location);

CREATE TABLE IF NOT EXISTS transit_line_stops (
    line_id VARCHAR(32) NOT NULL REFERENCES transit_lines(id) ON DELETE CASCADE,
    stop_id VARCHAR(64) NOT NULL REFERENCES transit_stops(id) ON DELETE CASCADE,
    stop_order INTEGER NOT NULL,
    PRIMARY KEY (line_id, stop_order)
);