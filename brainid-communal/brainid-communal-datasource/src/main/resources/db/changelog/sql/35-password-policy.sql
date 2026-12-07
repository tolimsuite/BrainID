INSERT INTO brainid_cnf_password_policy (id, minlength, maxlength, lowercase, uppercase, digits, specialchar, attempts, duration, expiration, username, history, dictionary, alphabetical, numerical, qwerty, occurances)
VALUES ('1', 8, 128, 1, 1, 1, 1, 5, 30, 0, 0, 0, 0, 0, 0, 0, 0)
ON CONFLICT (id) DO NOTHING;