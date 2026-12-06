-- Run as a MySQL administrator after 02_demo_data.sql. Replace the example password.
CREATE USER IF NOT EXISTS 'ems_app'@'localhost'
    IDENTIFIED BY 'REPLACE_WITH_YOUR_LOCAL_PASSWORD';

GRANT SELECT, INSERT ON `EMS`.`user_accounts` TO 'ems_app'@'localhost';
GRANT SELECT ON `EMS`.`cities` TO 'ems_app'@'localhost';
GRANT SELECT ON `EMS`.`states` TO 'ems_app'@'localhost';
GRANT SELECT ON `EMS`.`job_titles` TO 'ems_app'@'localhost';
GRANT SELECT ON `EMS`.`division` TO 'ems_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON `EMS`.`employees` TO 'ems_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON `EMS`.`addresses` TO 'ems_app'@'localhost';
GRANT SELECT, INSERT, UPDATE, DELETE ON `EMS`.`demographics` TO 'ems_app'@'localhost';
GRANT SELECT, INSERT, DELETE ON `EMS`.`employee_job_titles` TO 'ems_app'@'localhost';
GRANT SELECT, INSERT, DELETE ON `EMS`.`employee_division` TO 'ems_app'@'localhost';
GRANT SELECT, DELETE ON `EMS`.`payroll` TO 'ems_app'@'localhost';
-- Issue, replace, and consume one-time activation invitations.
GRANT SELECT, INSERT, UPDATE, DELETE ON `EMS`.`employee_activations` TO 'ems_app'@'localhost';
