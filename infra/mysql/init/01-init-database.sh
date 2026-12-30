#!/bin/bash
mysql -uroot -p"$MYSQL_ROOT_PASSWORD" <<SQL
CREATE DATABASE IF NOT EXISTS order_db;
CREATE DATABASE IF NOT EXISTS inventory_db;
CREATE DATABASE IF NOT EXISTS notification_db;

CREATE USER IF NOT EXISTS 'order_user'@'%' IDENTIFIED BY '${ORDER_DB_PASSWORD:?missing}';
CREATE USER IF NOT EXISTS 'inventory_user'@'%' IDENTIFIED BY '${INVENTORY_DB_PASSWORD:?missing}';
CREATE USER IF NOT EXISTS 'notification_user'@'%' IDENTIFIED BY '${NOTIFICATION_DB_PASSWORD:?missing}';

GRANT ALL PRIVILEGES ON order_db.* TO 'order_user'@'%';
GRANT ALL PRIVILEGES ON inventory_db.* TO 'inventory_user'@'%';
GRANT ALL PRIVILEGES ON notification_db.* TO 'notification_user'@'%';
SQL