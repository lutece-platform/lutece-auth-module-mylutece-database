-- liquibase formatted sql
--
-- Brings a database of the released 7.1.0 to 7.1.1. These changes were first written in update_db_mylutece_database-7.0.0-7.1.0.sql,
-- after 7.1.0 was built: a database already at 7.1.0 never runs a script whose target is 7.1.0 or below. The guards mark a change that is
-- already there as ran.
--

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-rev1.sql
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-rev2.sql
-- comment The lost password mail no longer holds a new password, only the link to choose one: the paragraph of the former new password is removed from the default mail, and its placeholder from a customized one
UPDATE core_template SET template_value = REPLACE( template_value, '<p>#i18n{mylutece.email_reinit.content.newPassword} : ${new_password}<br /></p>', '' ) WHERE template_name = 'mylutece_database_mailLostPassword';
UPDATE core_template SET template_value = REPLACE( template_value, '${new_password!}', '' ) WHERE template_name = 'mylutece_database_mailLostPassword';
UPDATE core_template SET template_value = REPLACE( template_value, '${new_password}', '' ) WHERE template_name = 'mylutece_database_mailLostPassword';
UPDATE core_template SET template_value = REPLACE( template_value, '#i18n{mylutece.email_reinit.content.text}', '#i18n{module.mylutece.database.email.lost_password.text}' ) WHERE template_name = 'mylutece_database_mailLostPassword';
UPDATE mylutece_database_user_parameter SET parameter_value = 'Réinitialisation de votre mot de passe' WHERE parameter_key = 'mail_lost_password_subject' AND parameter_value = 'Votre mot de passe a été réinitialisé';

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-rev2.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = DATABASE() AND table_name = 'mylutece_database_key' AND column_name = 'date_creation'
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-rev3.sql
-- comment The keys of the reinit links get a creation date, so that a key older than the configured validity is refused; the keys created before the upgrade get the date of the upgrade
ALTER TABLE mylutece_database_key ADD COLUMN date_creation TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL;

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-rev2-postgresql.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'mylutece_database_key' AND column_name = 'date_creation'
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-rev3-postgresql.sql
-- comment PostgreSQL twin of the block above (the schema of the site is read with current_schema())
ALTER TABLE mylutece_database_key ADD COLUMN date_creation TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL;

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-rev2-hsqldb.sql dbms:hsqldb
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = CURRENT_SCHEMA AND LOWER(table_name) = 'mylutece_database_key' AND LOWER(column_name) = 'date_creation'
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-rev3-hsqldb.sql
-- comment HSQLDB twin of the block above (HSQLDB stores the names in upper case)
ALTER TABLE mylutece_database_key ADD COLUMN date_creation TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL;

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-rev3.sql dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = DATABASE() AND table_name = 'mylutece_database_mail_request'
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-rev4.sql
-- comment Requests of the lost password and lost login pages (hashes of the e-mail and of the client address), to limit the mails they send
CREATE TABLE mylutece_database_mail_request (
	request_subject VARCHAR(64) NOT NULL,
	date_request TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE INDEX idx_mylutece_database_mail_request ON mylutece_database_mail_request (request_subject, date_request);

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-rev3-postgresql.sql dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = current_schema() AND table_name = 'mylutece_database_mail_request'
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-rev4-postgresql.sql
-- comment PostgreSQL twin of the block above (the schema of the site is read with current_schema())
CREATE TABLE mylutece_database_mail_request (
	request_subject VARCHAR(64) NOT NULL,
	date_request TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE INDEX idx_mylutece_database_mail_request ON mylutece_database_mail_request (request_subject, date_request);

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-rev3-hsqldb.sql dbms:hsqldb
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = CURRENT_SCHEMA AND LOWER(table_name) = 'mylutece_database_mail_request'
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-rev4-hsqldb.sql
-- comment HSQLDB twin of the block above (HSQLDB stores the names in upper case)
CREATE TABLE mylutece_database_mail_request (
	request_subject VARCHAR(64) NOT NULL,
	date_request TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL
);
CREATE INDEX idx_mylutece_database_mail_request ON mylutece_database_mail_request (request_subject, date_request);

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-rev4.sql
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-rev5.sql
-- comment The option "force the password change after a password reset" has no effect since the lost password page sends only a reset link: its stored value is removed (plugin-mylutece no longer reads it)
DELETE FROM mylutece_database_user_parameter WHERE parameter_key = 'force_change_password_reinit';

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-mylutece_database_user-autoincrement dbms:mariadb,mysql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = database() AND table_name = 'mylutece_database_user' AND column_name = 'mylutece_database_user_id' AND extra LIKE '%auto_increment%'
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-mylutece_database_user-autoincrement
-- comment The identifier of the users is generated by the database instead of SELECT MAX + 1, which gave the same identifier to two simultaneous creations (two self-registrations); NO_AUTO_VALUE_ON_ZERO keeps a row of identifier 0 as it is; the ALTER rebuilds the table, locked while it is copied (LUT-36370)
SET @lutece_sql_mode = @@SESSION.sql_mode;
SET SESSION sql_mode = CONCAT_WS( ',', NULLIF( @@SESSION.sql_mode, '' ), 'NO_AUTO_VALUE_ON_ZERO' );
ALTER TABLE mylutece_database_user MODIFY mylutece_database_user_id INT NOT NULL AUTO_INCREMENT;
SET SESSION sql_mode = @lutece_sql_mode;

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-mylutece_database_user-autoincrement-postgreSQL dbms:postgresql
-- preconditions onFail:MARK_RAN onError:WARN
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'mylutece_database_user' AND column_name = 'mylutece_database_user_id' AND ( column_default LIKE 'nextval%' OR is_identity = 'YES' )
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-mylutece_database_user-autoincrement-postgreSQL
-- comment PostgreSQL twin of the block above: a sequence owned by the column, as serial gives on a new installation, started after the greatest identifier
CREATE SEQUENCE IF NOT EXISTS mylutece_database_user_mylutece_database_user_id_seq;
ALTER SEQUENCE mylutece_database_user_mylutece_database_user_id_seq OWNED BY mylutece_database_user.mylutece_database_user_id;
ALTER TABLE mylutece_database_user ALTER COLUMN mylutece_database_user_id SET DEFAULT nextval( 'mylutece_database_user_mylutece_database_user_id_seq' );
SELECT setval( pg_get_serial_sequence( 'mylutece_database_user', 'mylutece_database_user_id' ), COALESCE( ( SELECT MAX( mylutece_database_user_id ) FROM mylutece_database_user ), 0 ) + 1, false );

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-mylutece_database_user-login-ci dbms:postgresql
-- preconditions onFail:CONTINUE onError:HALT onFailMessage:"mylutece-database: some logins differ only by case, the column login stays compared with case. Resolve them, then run the SQL of the release note of 7.1.1"
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM ( SELECT 'x' COLLATE lutece_ci AS probe ) p
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT LOWER( login ) FROM mylutece_database_user GROUP BY LOWER( login ) HAVING COUNT(*) > 1 ) d
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-mylutece_database_user-login-ci
-- comment The logins are compared without case, as the default collations of MariaDB/MySQL do: a user logs in whatever the case typed and two users cannot get logins differing only by case. The collation lutece_ci is created by lutece-core (8.1.1): without it the upgrade stops here. The column is converted only when no two logins differ only by case (with such logins, the unique constraint below could not be added); it is tried once, at the upgrade to 7.1.1. While some do, the plugin logs the identifiers of the users concerned at each start: resolve them, then run the SQL of the release note (they are never resolved automatically)
ALTER TABLE mylutece_database_user ALTER COLUMN login TYPE varchar(100) COLLATE lutece_ci;

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-mylutece_database_user-login-unique dbms:mariadb,mysql
-- preconditions onFail:CONTINUE onError:CONTINUE onFailMessage:"mylutece-database: the constraint uk_mylutece_database_user_login is not added: it exists already, or some users share a login. Resolve them, then run the SQL of the release note of 7.1.1"
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema = database() AND table_name = 'mylutece_database_user' AND constraint_name = 'uk_mylutece_database_user_login'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT login FROM mylutece_database_user GROUP BY login HAVING COUNT(*) > 1 ) d
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-mylutece_database_user-login-unique
-- comment Two users can no longer get the same login: the check of a free login and the insert are two requests, two creations made at the same time both passed the check. The constraint is added only when no login is shared by several users (logins compared with the collation of the column); it is tried once, at the upgrade to 7.1.1. While some are, the plugin logs the identifiers of the users concerned at each start: resolve them, then run the SQL of the release note (they are never resolved automatically)
ALTER TABLE mylutece_database_user ADD CONSTRAINT uk_mylutece_database_user_login UNIQUE ( login );

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-mylutece_database_user-login-unique-postgreSQL dbms:postgresql
-- preconditions onFail:CONTINUE onError:CONTINUE onFailMessage:"mylutece-database: the constraint uk_mylutece_database_user_login is not added: it exists already, or some users share a login. Resolve them, then run the SQL of the release note of 7.1.1"
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.table_constraints WHERE constraint_schema = current_schema() AND table_name = 'mylutece_database_user' AND constraint_name = 'uk_mylutece_database_user_login'
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'mylutece_database_user' AND column_name = 'login' AND collation_name = 'lutece_ci'
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM ( SELECT login FROM mylutece_database_user GROUP BY login HAVING COUNT(*) > 1 ) d
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-mylutece_database_user-login-unique-postgreSQL
-- comment PostgreSQL twin of the block above, added once the column compares the logins without case (collation lutece_ci, changeset above)
ALTER TABLE mylutece_database_user ADD CONSTRAINT uk_mylutece_database_user_login UNIQUE ( login );

-- changeset mylutece-database:update_db_mylutece_database-7.1.0-7.1.1.sql-mylutece_database_user-email-ci dbms:postgresql
-- preconditions onFail:MARK_RAN onError:HALT
-- precondition-sql-check expectedResult:1 SELECT COUNT(*) FROM ( SELECT 'x' COLLATE lutece_ci AS probe ) p
-- precondition-sql-check expectedResult:0 SELECT COUNT(*) FROM information_schema.columns WHERE table_schema = current_schema() AND table_name = 'mylutece_database_user' AND column_name = 'email' AND collation_name = 'lutece_ci'
-- comment formerly update_db_mylutece_database-7.0.0-7.1.0.sql-mylutece_database_user-email-ci
-- comment The e-mails are compared without case, as the default collations of MariaDB/MySQL do: the lost password and lost login pages and the check of the import find the users of an e-mail whatever the case typed. The collation lutece_ci is created by lutece-core (8.1.1): without it the upgrade stops here. Several users can share an e-mail (no constraint on the column): the conversion never fails on the data
ALTER TABLE mylutece_database_user ALTER COLUMN email TYPE varchar(100) COLLATE lutece_ci;
