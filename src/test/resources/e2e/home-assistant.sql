SET time_zone = '-03:00';

CREATE TABLE states_meta (
    metadata_id INT AUTO_INCREMENT PRIMARY KEY,
    entity_id   VARCHAR(255)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE states (
    state_id         INT AUTO_INCREMENT PRIMARY KEY,
    state            VARCHAR(255),
    last_updated_ts  DOUBLE,
    last_reported_ts DOUBLE,
    metadata_id      INT,
    KEY ix_states_metadata_id_last_updated_ts (metadata_id, last_updated_ts)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE statistics_meta (
    id           INT AUTO_INCREMENT PRIMARY KEY,
    statistic_id VARCHAR(255),
    source       VARCHAR(32),
    has_sum      BOOLEAN
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE statistics (
    id          INT AUTO_INCREMENT PRIMARY KEY,
    created_ts  DOUBLE,
    metadata_id INT,
    start_ts    DOUBLE,
    mean        DOUBLE,
    min         DOUBLE,
    max         DOUBLE,
    state       DOUBLE,
    sum         DOUBLE,
    UNIQUE KEY ix_statistics_statistic_id_start_ts (metadata_id, start_ts)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO states_meta (metadata_id, entity_id) VALUES
    (1, 'sensor.energia_teste'),
    (2, 'sensor.potencia_teste'),
    (3, 'sensor.outro_teste'),
    (4, 'binary_sensor.porta_teste'),
    (5, 'device_tracker.celular_teste');

INSERT INTO states (state, last_updated_ts, metadata_id) VALUES
    ('18.2', UNIX_TIMESTAMP('2026-01-10 01:00:00'), 1),
    ('0.0', UNIX_TIMESTAMP('2026-01-10 06:30:00'), 1),
    ('9.5', UNIX_TIMESTAMP('2026-01-10 12:00:00'), 1),
    ('21.4', UNIX_TIMESTAMP('2026-01-10 18:00:00'), 1),
    ('unavailable', UNIX_TIMESTAMP('2026-01-10 19:00:00'), 1),
    ('21.4', UNIX_TIMESTAMP('2026-01-11 00:30:00'), 1),
    ('1500', UNIX_TIMESTAMP('2026-01-10 10:00:00'), 2),
    ('3200', UNIX_TIMESTAMP('2026-01-10 12:00:00'), 2),
    ('unknown', UNIX_TIMESTAMP('2026-01-10 13:00:00'), 2),
    ('999', UNIX_TIMESTAMP('2026-01-10 12:00:00'), 3),
    ('off', UNIX_TIMESTAMP('2026-01-09 22:00:00'), 4),
    ('on', UNIX_TIMESTAMP('2026-01-10 08:00:00'), 4),
    ('off', UNIX_TIMESTAMP('2026-01-10 08:05:00'), 4),
    ('home', UNIX_TIMESTAMP('2026-01-10 08:00:00'), 5);

UPDATE states SET last_reported_ts = UNIX_TIMESTAMP('2026-01-10 20:00:00') WHERE metadata_id = 3;

INSERT INTO statistics_meta (id, statistic_id, source, has_sum) VALUES
    (1, 'sensor.energia_teste', 'recorder', TRUE),
    (2, 'sensor.potencia_teste', 'recorder', FALSE),
    (3, 'sensor.outro_teste', 'recorder', FALSE);

INSERT INTO statistics (metadata_id, start_ts, mean, state) VALUES
    (1, UNIX_TIMESTAMP('2026-01-09 10:00:00'), NULL, 5.0),
    (1, UNIX_TIMESTAMP('2026-01-09 23:00:00'), NULL, 12.3),
    (1, UNIX_TIMESTAMP('2026-01-10 23:00:00'), NULL, 21.4),
    (1, UNIX_TIMESTAMP('2026-02-01 12:00:00'), NULL, 30.0),
    (2, UNIX_TIMESTAMP('2026-01-09 12:00:00'), 2000.0, NULL),
    (3, UNIX_TIMESTAMP('2026-01-09 23:00:00'), 77.0, 77.0),
    (2, UNIX_TIMESTAMP(DATE_FORMAT(NOW(), '%Y-%m-%d %H:00:00')), 9000.0, NULL),
    (2, UNIX_TIMESTAMP(DATE_FORMAT(NOW() + INTERVAL 1 HOUR, '%Y-%m-%d %H:00:00')), 9000.0, NULL);
