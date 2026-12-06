-- Run first as a MySQL administrator on a fresh EMS database.
CREATE DATABASE IF NOT EXISTS `EMS`;
USE `EMS`;

CREATE TABLE `cities` (
  `cityID` int NOT NULL AUTO_INCREMENT,
  `cityName` varchar(100) NOT NULL,
  PRIMARY KEY (`cityID`)
) ENGINE=InnoDB AUTO_INCREMENT=3 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `states` (
  `stateID` int NOT NULL AUTO_INCREMENT,
  `stateAbbreviation` char(2) NOT NULL,
  PRIMARY KEY (`stateID`),
  UNIQUE KEY `stateAbbreviation` (`stateAbbreviation`)
) ENGINE=InnoDB AUTO_INCREMENT=2 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `job_titles` (
  `job_titleID` int NOT NULL,
  `job_title` varchar(125) NOT NULL,
  PRIMARY KEY (`job_titleID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `division` (
  `divID` int NOT NULL,
  `Name` varchar(100) DEFAULT NULL,
  `city` varchar(50) NOT NULL,
  `addressLine1` varchar(50) NOT NULL,
  `addressLine2` varchar(50) DEFAULT NULL,
  `state` varchar(50) DEFAULT NULL,
  `country` varchar(50) NOT NULL,
  `postalCode` varchar(15) NOT NULL,
  PRIMARY KEY (`divID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `employees` (
  `empID` int NOT NULL AUTO_INCREMENT,
  `Fname` varchar(65) NOT NULL,
  `Lname` varchar(65) NOT NULL,
  `email` varchar(65) NOT NULL,
  `HireDate` date DEFAULT NULL,
  `Salary` decimal(10,2) NOT NULL,
  `SSN` varchar(12) DEFAULT NULL,
  PRIMARY KEY (`empID`)
) ENGINE=InnoDB AUTO_INCREMENT=27 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `addresses` (
  `empID` int NOT NULL,
  `street` varchar(150) NOT NULL,
  `cityID` int NOT NULL,
  `stateID` int NOT NULL,
  `zip` varchar(10) NOT NULL,
  PRIMARY KEY (`empID`),
  KEY `cityID` (`cityID`),
  KEY `stateID` (`stateID`),
  CONSTRAINT `addresses_ibfk_1` FOREIGN KEY (`empID`) REFERENCES `employees` (`empID`),
  CONSTRAINT `addresses_ibfk_2` FOREIGN KEY (`cityID`) REFERENCES `cities` (`cityID`),
  CONSTRAINT `addresses_ibfk_3` FOREIGN KEY (`stateID`) REFERENCES `states` (`stateID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `demographics` (
  `empID` int NOT NULL,
  `DOB` date DEFAULT NULL,
  `mobilePhone` varchar(20) DEFAULT NULL,
  `emergencyContactName` varchar(100) DEFAULT NULL,
  `emergencyContactMobile` varchar(20) DEFAULT NULL,
  PRIMARY KEY (`empID`),
  CONSTRAINT `demographics_ibfk_1` FOREIGN KEY (`empID`) REFERENCES `employees` (`empID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `employee_job_titles` (
  `empID` int NOT NULL,
  `job_titleID` int NOT NULL,
  PRIMARY KEY (`empID`,`job_titleID`),
  KEY `fk_jobtitles_title` (`job_titleID`),
  CONSTRAINT `fk_jobtitles_employee` FOREIGN KEY (`empID`) REFERENCES `employees` (`empID`),
  CONSTRAINT `fk_jobtitles_title` FOREIGN KEY (`job_titleID`) REFERENCES `job_titles` (`job_titleID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `employee_division` (
  `empid` int NOT NULL,
  `divID` int NOT NULL,
  PRIMARY KEY (`empid`,`divID`),
  KEY `fk_division_division` (`divID`),
  CONSTRAINT `fk_division_division` FOREIGN KEY (`divID`) REFERENCES `division` (`divID`),
  CONSTRAINT `fk_division_employee` FOREIGN KEY (`empid`) REFERENCES `employees` (`empID`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `payroll` (
  `payID` int NOT NULL AUTO_INCREMENT,
  `pay_date` date DEFAULT NULL,
  `earnings` decimal(8,2) DEFAULT NULL,
  `fed_tax` decimal(7,2) DEFAULT NULL,
  `fed_med` decimal(7,2) DEFAULT NULL,
  `fed_SS` decimal(7,2) DEFAULT NULL,
  `state_tax` decimal(7,2) DEFAULT NULL,
  `retire_401k` decimal(7,2) DEFAULT NULL,
  `health_care` decimal(7,2) DEFAULT NULL,
  `empID` int NOT NULL,
  PRIMARY KEY (`payID`),
  KEY `fk_payroll_employee` (`empID`),
  CONSTRAINT `fk_payroll_employee` FOREIGN KEY (`empID`) REFERENCES `employees` (`empID`)
) ENGINE=InnoDB AUTO_INCREMENT=142 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE `user_accounts` (
  `user_id` int unsigned NOT NULL AUTO_INCREMENT,
  `username` varchar(80) NOT NULL,
  `password_hash` varchar(255) NOT NULL,
  `role` enum('HR_ADMIN','EMPLOYEE') NOT NULL,
  `empID` int NOT NULL,
  PRIMARY KEY (`user_id`),
  UNIQUE KEY `uq_user_accounts_username` (`username`),
  UNIQUE KEY `uq_user_accounts_empID` (`empID`),
  CONSTRAINT `fk_user_accounts_employee` FOREIGN KEY (`empID`) REFERENCES `employees` (`empID`) ON DELETE CASCADE
) ENGINE=InnoDB AUTO_INCREMENT=24 DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

-- Pending one-time account invitations issued by HR.
CREATE TABLE `employee_activations` (
    `empID` int NOT NULL PRIMARY KEY,
    `code_hash` binary(32) NOT NULL,
    `expires_at` timestamp NOT NULL,
    CONSTRAINT `fk_activation_employee` FOREIGN KEY (`empID`) REFERENCES `employees` (`empID`) ON DELETE CASCADE
) ENGINE=InnoDB;
