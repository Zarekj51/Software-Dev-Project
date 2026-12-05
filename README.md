# Company Z Employee Management System

CSc3350 Software Development, Fall 2026. Team 11.

Team: Jamyia Boone, Joseph Hodges, Zarek Johnson, Benz Josue, Amal Pushp

## What is this?

This is our class project for CSc3350. Company Z has around 75 employees and wants to grow to about 225 in the next two years. Right now one HR person handles everything in DBeaver using the MySQL root account, and everyone else just gets a PDF of their pay stub and a W-2 once a year. Not great.

So we're building a Java app that sits on top of a MySQL database. There are two kinds of users, HR Admin and General Employee, and each one only gets to see and do what they're supposed to.

## What it does

HR Admin can:
- Log in and have full access to the employee data
- Search for someone by name, DOB, SSN or empID, then edit their info
- Add a new employee (MySQL makes the empID for us)
- Delete an employee, but it asks "are you sure?" first
- Give raises by a percentage to everyone under a salary limit
- Run reports: total monthly pay by job title, total monthly pay by division, and all employees grouped by job title

General Employee can:
- Log in and see their own pay and personal info
- Search and view info (read-only, no editing)
- See their pay statement history, newest first

Everybody can:
- See new hires in a date range

## What we used

- Java (console or Swing, we're still deciding)
- MySQL, either on our own computers or on Aiven.io
- JDBC with the MySQL Connector/J driver
- No frameworks. The professor said no micro-frameworks, HTML, JavaScript, Node.js, React or Spring Boot, so it's all plain Java.

## How the code is organized

```
src/
  model/     Employee, Address, City, State, Demographics, Division,
             JobTitle, PayrollRecord, UserAccount, Role
  dao/       DBConnection, EmployeeDAO, PayrollDAO, UserAccountDAO
  service/   AuthService, EmployeeService, SalaryService, ReportService
  ui/        LoginScreen, HRAdminScreen, EmployeeScreen
sql/         schema and test data scripts
docs/        our SDD (design document)
```

The names come from the class diagrams in our SDD, so if you change a name in the code, update the diagram too.

## Setting up the database

Tables: employees, addresses, cities, states, demographics, division, employee_division, job_titles, employee_job_titles, payroll, and userAccounts (for logging in).

1. Make a new database in MySQL.
2. Run the schema script in `sql/` to create the tables.
3. Run the seed data script to load some fake employees, pay records and user accounts.
4. Make a MySQL user just for the app with SELECT, INSERT, UPDATE and DELETE on this database. Don't use root!

## Config

Make a file called `config.properties` next to the program. Don't commit it, since it has the password in it.

```
db.url=jdbc:mysql://localhost:3306/YOUR_DATABASE_NAME
db.user=YOUR_APP_USER
db.password=YOUR_PASSWORD
```

If you're using Aiven, put the host, port and login from your Aiven page into those same three lines.

## Running it

You need JDK 17 or newer, MySQL (or an Aiven MySQL service), and the MySQL Connector/J jar.

Compile and run it like this. Change the paths and the main class name to match what we actually end up with:

```
javac -cp lib/mysql-connector-j.jar -d out $(find src -name "*.java")
java -cp out:lib/mysql-connector-j.jar Main
```

On Windows, use `;` instead of `:` in the classpath.

When it starts, log in with one of the test accounts. HR Admin accounts get the admin menu and General Employee accounts get the employee menu.

## Testing

Our SDD has test cases for each programming task: updating an employee, deleting with confirmation, the salary raise, adding an employee, and pay history. Reset the test data before each test, and check the database afterward, not just what the screen says.

## Rules we're following

- Adding, updating, deleting and the salary raise all use a JDBC transaction. If something fails halfway, everything gets rolled back so we don't end up with half an employee.
- Every SQL query uses prepared statements (no putting user input straight into the query).
- Passwords are stored as hashes, never plain text.
- A General Employee can only see their own stuff.
- Giving raises doesn't change old pay statements.

## Docs

Everything about the design is in the SDD: the database schema, class diagrams, programming tasks, test cases and sequence diagrams.This is a repo for all of our software dev project work, including all of the sequence diagrams, java files, and sql files.
