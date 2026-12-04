# Copy to .env.ps1 and fill values for your own MySQL database.
$env:DB_URL='jdbc:mysql://localhost:3306/borrow_campus?connectionTimeZone=Asia/Seoul&forceConnectionTimeZoneToSession=true&characterEncoding=UTF-8'
$env:DB_USER='borrow_app'
$env:DB_PASSWORD='CHANGE_ME'
$env:PORT='8080'
# Use sql/schema.sql and sql/seed.sql manually. Automatic MySQL initialization is off.
$env:INIT_DB='false'
