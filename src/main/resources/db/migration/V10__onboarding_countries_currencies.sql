INSERT INTO currency (currency_code, numeric_code, name, minor_units, is_enabled)
VALUES ('KES', '404', 'Kenyan shilling', 2, 1),
       ('UGX', '800', 'Ugandan shilling', 0, 1),
       ('TZS', '834', 'Tanzanian shilling', 2, 1),
       ('RWF', '646', 'Rwandan franc', 0, 1)
ON DUPLICATE KEY UPDATE is_enabled = VALUES(is_enabled);

INSERT INTO country (country_code, alpha3_code, numeric_code, name, currency_id, dial_code, national_number_length)
VALUES ('KE', 'KEN', '404', 'Kenya', (SELECT id FROM currency WHERE currency_code = 'KES'), '254', 9),
       ('UG', 'UGA', '800', 'Uganda', (SELECT id FROM currency WHERE currency_code = 'UGX'), '256', 9),
       ('TZ', 'TZA', '834', 'Tanzania', (SELECT id FROM currency WHERE currency_code = 'TZS'), '255', 9),
       ('RW', 'RWA', '646', 'Rwanda', (SELECT id FROM currency WHERE currency_code = 'RWF'), '250', 9)
ON DUPLICATE KEY UPDATE name = VALUES(name), currency_id = VALUES(currency_id);
