-- Лінії громадського транспорту Києва: 3 гілки метро, швидкісний трамвай №1, тролейбус №5, автобус №118
INSERT INTO transit_lines (id, short_name, name, vehicle_type, avg_speed_mps, headway_seconds) VALUES
    ('M1', 'Метро M1', 'Святошинсько-Броварська лінія', 'METRO', 10.5, 240),
    ('M2', 'Метро M2', 'Оболонсько-Теремківська лінія', 'METRO', 10.5, 240),
    ('M3', 'Метро M3', 'Сирецько-Печерська лінія', 'METRO', 10.5, 300),
    ('TRAM_1', 'Трамвай 1', 'Швидкісний трамвай (Старовокзальна - Борщагівка)', 'TRAM', 7.5, 360),
    ('TROL_5', 'Тролейбус 5', 'Проспект Берестейський - Площа Українських Героїв', 'TROLLEYBUS', 6.0, 480),
    ('BUS_118', 'Автобус 118', 'КПІ - Палац спорту - Чернігівська', 'BUS', 6.5, 600)
ON CONFLICT (id) DO NOTHING;

-- Станції метро M1 (червона гілка)
INSERT INTO transit_stops (id, name, latitude, longitude, location, transfer_group) VALUES
    ('m1_akademmistechko', 'Академмістечко', 50.4650, 30.3550, ST_SetSRID(ST_MakePoint(30.3550, 50.4650), 4326)::geography, NULL),
    ('m1_zhytomyrska', 'Житомирська', 50.4560, 30.3645, ST_SetSRID(ST_MakePoint(30.3645, 50.4560), 4326)::geography, NULL),
    ('m1_sviatoshyn', 'Святошин', 50.4576, 30.3879, ST_SetSRID(ST_MakePoint(30.3879, 50.4576), 4326)::geography, NULL),
    ('m1_nyvky', 'Нивки', 50.4586, 30.4040, ST_SetSRID(ST_MakePoint(30.4040, 50.4586), 4326)::geography, 'HUB_NYVKY'),
    ('m1_beresteiska', 'Берестейська', 50.4586, 30.4198, ST_SetSRID(ST_MakePoint(30.4198, 50.4586), 4326)::geography, 'HUB_BERESTEISKA'),
    ('m1_shuliavska', 'Шулявська', 50.4547, 30.4455, ST_SetSRID(ST_MakePoint(30.4455, 50.4547), 4326)::geography, 'HUB_SHULIAVSKA'),
    ('m1_kpi', 'Політехнічний інститут', 50.4508, 30.4664, ST_SetSRID(ST_MakePoint(30.4664, 50.4508), 4326)::geography, 'HUB_KPI'),
    ('m1_vokzalna', 'Вокзальна', 50.4418, 30.4883, ST_SetSRID(ST_MakePoint(30.4883, 50.4418), 4326)::geography, 'HUB_VOKZALNA'),
    ('m1_universytet', 'Університет', 50.4442, 30.5060, ST_SetSRID(ST_MakePoint(30.5060, 50.4442), 4326)::geography, 'HUB_UNIVERSYTET'),
    ('m1_teatralna', 'Театральна', 50.4451, 30.5180, ST_SetSRID(ST_MakePoint(30.5180, 50.4451), 4326)::geography, 'HUB_TEATRALNA'),
    ('m1_khreshchatyk', 'Хрещатик', 50.4472, 30.5228, ST_SetSRID(ST_MakePoint(30.5228, 50.4472), 4326)::geography, 'HUB_MAIDAN'),
    ('m1_arsenalna', 'Арсенальна', 50.4443, 30.5455, ST_SetSRID(ST_MakePoint(30.5455, 50.4443), 4326)::geography, NULL),
    ('m1_dnipro', 'Дніпро', 50.4412, 30.5594, ST_SetSRID(ST_MakePoint(30.5594, 50.4412), 4326)::geography, NULL),
    ('m1_hidropark', 'Гідропарк', 50.4458, 30.5772, ST_SetSRID(ST_MakePoint(30.5772, 50.4458), 4326)::geography, NULL),
    ('m1_livoberezhna', 'Лівобережна', 50.4519, 30.5982, ST_SetSRID(ST_MakePoint(30.5982, 50.4519), 4326)::geography, NULL),
    ('m1_darnytsia', 'Дарниця', 50.4557, 30.6134, ST_SetSRID(ST_MakePoint(30.6134, 50.4557), 4326)::geography, NULL),
    ('m1_chernihivska', 'Чернігівська', 50.4599, 30.6309, ST_SetSRID(ST_MakePoint(30.6309, 50.4599), 4326)::geography, 'HUB_CHERNIHIVSKA'),
    ('m1_lisova', 'Лісова', 50.4646, 30.6451, ST_SetSRID(ST_MakePoint(30.6451, 50.4646), 4326)::geography, NULL)
ON CONFLICT (id) DO NOTHING;

-- Станції метро M2 (синя гілка)
INSERT INTO transit_stops (id, name, latitude, longitude, location, transfer_group) VALUES
    ('m2_heroiv_dnipra', 'Героїв Дніпра', 50.5227, 30.4987, ST_SetSRID(ST_MakePoint(30.4987, 50.5227), 4326)::geography, NULL),
    ('m2_minska', 'Мінська', 50.5122, 30.4985, ST_SetSRID(ST_MakePoint(30.4985, 50.5122), 4326)::geography, NULL),
    ('m2_obolon', 'Оболонь', 50.5013, 30.4981, ST_SetSRID(ST_MakePoint(30.4981, 50.5013), 4326)::geography, NULL),
    ('m2_pochaina', 'Почайна', 50.4864, 30.4979, ST_SetSRID(ST_MakePoint(30.4979, 50.4864), 4326)::geography, NULL),
    ('m2_tarasa_shevchenka', 'Тараса Шевченка', 50.4730, 30.5053, ST_SetSRID(ST_MakePoint(30.5053, 50.4730), 4326)::geography, NULL),
    ('m2_kontraktova', 'Контрактова площа', 50.4653, 30.5166, ST_SetSRID(ST_MakePoint(30.5166, 50.4653), 4326)::geography, NULL),
    ('m2_poshtova', 'Поштова площа', 50.4591, 30.5250, ST_SetSRID(ST_MakePoint(30.5250, 50.4591), 4326)::geography, NULL),
    ('m2_maidan', 'Майдан Незалежності', 50.4501, 30.5241, ST_SetSRID(ST_MakePoint(30.5241, 50.4501), 4326)::geography, 'HUB_MAIDAN'),
    ('m2_ploshcha_heroiv', 'Площа Українських Героїв', 50.4393, 30.5168, ST_SetSRID(ST_MakePoint(30.5168, 50.4393), 4326)::geography, 'HUB_PALATS_SPORTU'),
    ('m2_olimpiiska', 'Олімпійська', 50.4323, 30.5164, ST_SetSRID(ST_MakePoint(30.5164, 50.4323), 4326)::geography, NULL),
    ('m2_palats_ukraina', 'Палац «Україна»', 50.4209, 30.5210, ST_SetSRID(ST_MakePoint(30.5210, 50.4209), 4326)::geography, NULL),
    ('m2_lybidska', 'Либідська', 50.4130, 30.5244, ST_SetSRID(ST_MakePoint(30.5244, 50.4130), 4326)::geography, NULL),
    ('m2_demiivska', 'Деміївська', 50.4048, 30.5168, ST_SetSRID(ST_MakePoint(30.5168, 50.4048), 4326)::geography, NULL),
    ('m2_holosiivska', 'Голосіївська', 50.3975, 30.5085, ST_SetSRID(ST_MakePoint(30.5085, 50.3975), 4326)::geography, NULL),
    ('m2_vasylkivska', 'Васильківська', 50.3933, 30.4883, ST_SetSRID(ST_MakePoint(30.4883, 50.3933), 4326)::geography, NULL),
    ('m2_vdnh', 'Виставковий центр', 50.3824, 30.4775, ST_SetSRID(ST_MakePoint(30.4775, 50.3824), 4326)::geography, NULL),
    ('m2_ipodrom', 'Іподром', 50.3764, 30.4689, ST_SetSRID(ST_MakePoint(30.4689, 50.3764), 4326)::geography, NULL),
    ('m2_teremky', 'Теремки', 50.3672, 30.4542, ST_SetSRID(ST_MakePoint(30.4542, 50.3672), 4326)::geography, NULL)
ON CONFLICT (id) DO NOTHING;

-- Станції метро M3 (зелена гілка)
INSERT INTO transit_stops (id, name, latitude, longitude, location, transfer_group) VALUES
    ('m3_syrets', 'Сирець', 50.4765, 30.4310, ST_SetSRID(ST_MakePoint(30.4310, 50.4765), 4326)::geography, NULL),
    ('m3_dorohozhychi', 'Дорогожичі', 50.4737, 30.4493, ST_SetSRID(ST_MakePoint(30.4493, 50.4737), 4326)::geography, NULL),
    ('m3_lukianivska', 'Лук''янівська', 50.4624, 30.4819, ST_SetSRID(ST_MakePoint(30.4819, 50.4624), 4326)::geography, NULL),
    ('m3_zoloti_vorota', 'Золоті ворота', 50.4483, 30.5133, ST_SetSRID(ST_MakePoint(30.5133, 50.4483), 4326)::geography, 'HUB_TEATRALNA'),
    ('m3_palats_sportu', 'Палац спорту', 50.4381, 30.5208, ST_SetSRID(ST_MakePoint(30.5208, 50.4381), 4326)::geography, 'HUB_PALATS_SPORTU'),
    ('m3_klovska', 'Кловська', 50.4369, 30.5318, ST_SetSRID(ST_MakePoint(30.5318, 50.4369), 4326)::geography, NULL),
    ('m3_pecherska', 'Печерська', 50.4276, 30.5389, ST_SetSRID(ST_MakePoint(30.5389, 50.4276), 4326)::geography, 'HUB_PECHERSKA'),
    ('m3_zvirynetska', 'Звіринецька', 50.4179, 30.5450, ST_SetSRID(ST_MakePoint(30.5450, 50.4179), 4326)::geography, NULL),
    ('m3_vydubychi', 'Видубичі', 50.4022, 30.5608, ST_SetSRID(ST_MakePoint(30.5608, 50.4022), 4326)::geography, NULL),
    ('m3_slavutych', 'Славутич', 50.3941, 30.6042, ST_SetSRID(ST_MakePoint(30.6042, 50.3941), 4326)::geography, NULL),
    ('m3_osokorky', 'Осокорки', 50.3956, 30.6159, ST_SetSRID(ST_MakePoint(30.6159, 50.3956), 4326)::geography, NULL),
    ('m3_pozniaky', 'Позняки', 50.3982, 30.6334, ST_SetSRID(ST_MakePoint(30.6334, 50.3982), 4326)::geography, NULL),
    ('m3_kharkivska', 'Харківська', 50.4009, 30.6524, ST_SetSRID(ST_MakePoint(30.6524, 50.4009), 4326)::geography, NULL)
ON CONFLICT (id) DO NOTHING;

-- Наземний транспорт: швидкісний трамвай №1, тролейбус №5, автобус №118
INSERT INTO transit_stops (id, name, latitude, longitude, location, transfer_group) VALUES
    ('tram_starovokzalna', 'Старовокзальна', 50.4430, 30.4894, ST_SetSRID(ST_MakePoint(30.4894, 50.4430), 4326)::geography, 'HUB_VOKZALNA'),
    ('tram_halytska', 'Галицька площа', 50.4468, 30.4922, ST_SetSRID(ST_MakePoint(30.4922, 50.4468), 4326)::geography, 'HUB_HALYTSKA'),
    ('tram_politekhnichna', 'Станція Політехнічна (КПІ)', 50.4463, 30.4648, ST_SetSRID(ST_MakePoint(30.4648, 50.4463), 4326)::geography, 'HUB_KPI'),
    ('tram_polova', 'Польова (КПІ)', 50.4455, 30.4535, ST_SetSRID(ST_MakePoint(30.4535, 50.4455), 4326)::geography, NULL),
    ('tram_industrialna', 'Індустріальна', 50.4443, 30.4431, ST_SetSRID(ST_MakePoint(30.4431, 50.4443), 4326)::geography, NULL),
    ('tram_nau', 'Національний авіаційний університет', 50.4392, 30.4307, ST_SetSRID(ST_MakePoint(30.4307, 50.4392), 4326)::geography, NULL),
    ('tram_borshchahivka', 'Борщагівка (Кільцева)', 50.4281, 30.3820, ST_SetSRID(ST_MakePoint(30.3820, 50.4281), 4326)::geography, NULL),
    ('bus_rusanivka', 'Русанівська набережна', 50.4395, 30.5944, ST_SetSRID(ST_MakePoint(30.5944, 50.4395), 4326)::geography, NULL)
ON CONFLICT (id) DO NOTHING;

-- Послідовність зупинок для M1
INSERT INTO transit_line_stops (line_id, stop_id, stop_order) VALUES
    ('M1', 'm1_akademmistechko', 1), ('M1', 'm1_zhytomyrska', 2), ('M1', 'm1_sviatoshyn', 3),
    ('M1', 'm1_nyvky', 4), ('M1', 'm1_beresteiska', 5), ('M1', 'm1_shuliavska', 6),
    ('M1', 'm1_kpi', 7), ('M1', 'm1_vokzalna', 8), ('M1', 'm1_universytet', 9),
    ('M1', 'm1_teatralna', 10), ('M1', 'm1_khreshchatyk', 11), ('M1', 'm1_arsenalna', 12),
    ('M1', 'm1_dnipro', 13), ('M1', 'm1_hidropark', 14), ('M1', 'm1_livoberezhna', 15),
    ('M1', 'm1_darnytsia', 16), ('M1', 'm1_chernihivska', 17), ('M1', 'm1_lisova', 18)
ON CONFLICT DO NOTHING;

-- Послідовність зупинок для M2
INSERT INTO transit_line_stops (line_id, stop_id, stop_order) VALUES
    ('M2', 'm2_heroiv_dnipra', 1), ('M2', 'm2_minska', 2), ('M2', 'm2_obolon', 3),
    ('M2', 'm2_pochaina', 4), ('M2', 'm2_tarasa_shevchenka', 5), ('M2', 'm2_kontraktova', 6),
    ('M2', 'm2_poshtova', 7), ('M2', 'm2_maidan', 8), ('M2', 'm2_ploshcha_heroiv', 9),
    ('M2', 'm2_olimpiiska', 10), ('M2', 'm2_palats_ukraina', 11), ('M2', 'm2_lybidska', 12),
    ('M2', 'm2_demiivska', 13), ('M2', 'm2_holosiivska', 14), ('M2', 'm2_vasylkivska', 15),
    ('M2', 'm2_vdnh', 16), ('M2', 'm2_ipodrom', 17), ('M2', 'm2_teremky', 18)
ON CONFLICT DO NOTHING;

-- Послідовність зупинок для M3
INSERT INTO transit_line_stops (line_id, stop_id, stop_order) VALUES
    ('M3', 'm3_syrets', 1), ('M3', 'm3_dorohozhychi', 2), ('M3', 'm3_lukianivska', 3),
    ('M3', 'm3_zoloti_vorota', 4), ('M3', 'm3_palats_sportu', 5), ('M3', 'm3_klovska', 6),
    ('M3', 'm3_pecherska', 7), ('M3', 'm3_zvirynetska', 8), ('M3', 'm3_vydubychi', 9),
    ('M3', 'm3_slavutych', 10), ('M3', 'm3_osokorky', 11), ('M3', 'm3_pozniaky', 12),
    ('M3', 'm3_kharkivska', 13)
ON CONFLICT DO NOTHING;

-- Послідовність зупинок для Швидкісного трамвая №1
INSERT INTO transit_line_stops (line_id, stop_id, stop_order) VALUES
    ('TRAM_1', 'tram_starovokzalna', 1), ('TRAM_1', 'tram_halytska', 2),
    ('TRAM_1', 'tram_politekhnichna', 3), ('TRAM_1', 'tram_polova', 4),
    ('TRAM_1', 'tram_industrialna', 5), ('TRAM_1', 'tram_nau', 6),
    ('TRAM_1', 'tram_borshchahivka', 7)
ON CONFLICT DO NOTHING;

-- Послідовність зупинок для Тролейбуса №5
INSERT INTO transit_line_stops (line_id, stop_id, stop_order) VALUES
    ('TROL_5', 'm2_ploshcha_heroiv', 1), ('TROL_5', 'm1_universytet', 2),
    ('TROL_5', 'tram_halytska', 3), ('TROL_5', 'm1_kpi', 4),
    ('TROL_5', 'm1_shuliavska', 5), ('TROL_5', 'm1_beresteiska', 6),
    ('TROL_5', 'm1_nyvky', 7)
ON CONFLICT DO NOTHING;

-- Послідовність зупинок для Автобуса №118
INSERT INTO transit_line_stops (line_id, stop_id, stop_order) VALUES
    ('BUS_118', 'm1_kpi', 1), ('BUS_118', 'tram_halytska', 2),
    ('BUS_118', 'm3_palats_sportu', 3), ('BUS_118', 'm3_pecherska', 4),
    ('BUS_118', 'bus_rusanivka', 5), ('BUS_118', 'm1_chernihivska', 6)
ON CONFLICT DO NOTHING;