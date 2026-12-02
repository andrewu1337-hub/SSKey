# Ключ подписи SSKey

Открытый keystore (`keys/sskey.jks`) НЕ хранится в репозитории. Здесь лежит только
зашифрованная копия:

- `sskey.jks.enc` — keystore, AES-256-CBC (PBKDF2, 200000 итераций)
- `keystore.properties.enc` — пароли к нему, тем же шифром

CI расшифровывает их одним секретом `SIGNING_PASSPHRASE` (GitHub → Settings →
Secrets and variables → Actions) и собирает подписанный APK. Пароль нигде в
репозитории не хранится.

Локальная сборка: положи расшифрованные `keys/sskey.jks` и `keys/keystore.properties`
(папка `keys/` в .gitignore).
