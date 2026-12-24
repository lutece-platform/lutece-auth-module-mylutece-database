-- liquibase formatted sql
-- changeset mylutece-database:create_db_mylutece_database.sql
-- preconditions onFail:MARK_RAN onError:WARN
--
-- Table struture for mylutece_database_user
--
DROP TABLE IF EXISTS mylutece_database_user;
CREATE TABLE mylutece_database_user (
  mylutece_database_user_id int AUTO_INCREMENT NOT NULL,
  login varchar(100) DEFAULT '' NOT NULL,
  password long varchar NOT NULL,
  name_given varchar(100) DEFAULT '' NOT NULL,
  name_family varchar(100) DEFAULT '' NOT NULL,
  email varchar(100) DEFAULT NULL,
  is_active SMALLINT DEFAULT 0 NOT NULL,
  reset_password SMALLINT DEFAULT 0 NOT NULL,
  password_max_valid_date TIMESTAMP NULL,
  account_max_valid_date BIGINT NULL,
  nb_alerts_sent INTEGER DEFAULT 0 NOT NULL,
  last_login TIMESTAMP DEFAULT '1980-01-01 00:00:00',
  PRIMARY KEY (mylutece_database_user_id),
  CONSTRAINT uk_mylutece_database_user_login UNIQUE (login)
);


--
-- Table struture for mylutece_database_user_role
--
DROP TABLE IF EXISTS mylutece_database_user_role;
CREATE TABLE mylutece_database_user_role (
  mylutece_database_user_id int DEFAULT '0' NOT NULL,
  role_key varchar(50) DEFAULT '' NOT NULL,
  PRIMARY KEY  (mylutece_database_user_id,role_key)
);


--
-- Table struture for mylutece_database_user_group
--
DROP TABLE IF EXISTS mylutece_database_user_group;
CREATE TABLE mylutece_database_user_group (
  mylutece_database_user_id int DEFAULT '0' NOT NULL,
  group_key varchar(100) DEFAULT '' NOT NULL,
  PRIMARY KEY  (mylutece_database_user_id,group_key)
);

--
-- Table struture for table mylutece_database_group
--
DROP TABLE IF EXISTS mylutece_database_group;
CREATE TABLE mylutece_database_group (
	group_key varchar(100) default '0' NOT NULL,
	group_description varchar(200) default NULL,
	PRIMARY KEY (group_key)
);

--
-- Table struture for table mylutece_database_group_role
--
DROP TABLE IF EXISTS mylutece_database_group_role;
CREATE TABLE mylutece_database_group_role (
	group_key varchar(100) default '0' NOT NULL,
	role_key varchar(50) default '0' NOT NULL,
	PRIMARY KEY (group_key,role_key)
);

--
-- Table structure for table mylutece_database_user_parameter
--
DROP TABLE IF EXISTS mylutece_database_user_parameter;
CREATE TABLE mylutece_database_user_parameter (
	parameter_key varchar(100) NOT NULL,
	parameter_value varchar(100) NOT NULL,
	PRIMARY KEY (parameter_key)
);

--
-- Table structure for table mylutece_database_key
--
DROP TABLE IF EXISTS mylutece_database_key;
CREATE TABLE mylutece_database_key(
	mylutece_database_user_key VARCHAR(255) NOT NULL,
	mylutece_database_user_id INT DEFAULT 0 NOT NULL,	
	date_creation TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
	PRIMARY KEY (mylutece_database_user_key)
);

--
-- Requests of the lost password and lost login pages (hashes of the e-mail and of the client address), to limit the mails they send
--
DROP TABLE IF EXISTS mylutece_database_mail_request;
CREATE TABLE mylutece_database_mail_request (
	request_subject VARCHAR(64) NOT NULL,
	date_request TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE INDEX idx_mylutece_database_mail_request ON mylutece_database_mail_request (request_subject, date_request);

DROP TABLE IF EXISTS mylutece_database_user_password_history;
CREATE  TABLE mylutece_database_user_password_history (
  mylutece_database_user_id INT NOT NULL ,
  password long VARCHAR NOT NULL ,
  date_password_change TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
  PRIMARY KEY (mylutece_database_user_id, date_password_change)
);

-- changeset mylutece-database:create_db_mylutece_database.sql-login-ci dbms:postgresql
-- preconditions onFail:HALT onError:HALT
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM ( SELECT 'x' COLLATE lutece_ci AS probe ) p
-- comment The logins are compared without case, as the default collations of MariaDB/MySQL do: a user logs in whatever the case typed and two users cannot get logins differing only by case. The collation lutece_ci is created by lutece-core (8.1.0): without it the installation stops here
ALTER TABLE mylutece_database_user ALTER COLUMN login TYPE varchar(100) COLLATE lutece_ci;

-- changeset mylutece-database:create_db_mylutece_database.sql-email-ci dbms:postgresql
-- preconditions onFail:HALT onError:HALT
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM ( SELECT 'x' COLLATE lutece_ci AS probe ) p
-- comment The e-mails are compared without case, as the default collations of MariaDB/MySQL do: the lost password and lost login pages and the check of the import find the users of an e-mail whatever the case typed. The collation lutece_ci is created by lutece-core (8.1.0): without it the installation stops here
ALTER TABLE mylutece_database_user ALTER COLUMN email TYPE varchar(100) COLLATE lutece_ci;
