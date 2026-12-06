# Example Employee Management System

Team 11’s Java Swing app for employee self-service, HR administration, and payroll reporting. The app stores its data in MySQL.

[Final Software Design Document](project_file/Example_Employee_Management_System_SDD_Team11_Styled.pdf)

## Run the app

### 1. Get the tools

- **JDK 21 or later.** Run `java -version` to check your Java version.
- **VS Code with Java support** to launch the app.
- **MySQL Server** running locally and **DBeaver** to run the setup scripts.
- **MySQL Connector/J**. Unzip the download and locate the driver file ending in `.jar`.

### 2. Set up MySQL

In DBeaver, connect to your local MySQL server as a MySQL administrator and run each file as a full SQL script, in this order. Use a fresh `EMS` database for the demo setup.

1. [`01_schema.sql`](database/01_schema.sql) creates the `EMS` database and tables.
2. [`02_demo_data.sql`](database/02_demo_data.sql) adds the demo employees, accounts, and payroll records. Run it once per fresh database.
3. [`03_app_user_grants.sql`](database/03_app_user_grants.sql) creates the `ems_app` MySQL account and grants app access. Replace the example password in your local script before running it and keep that password out of Git. If `ems_app` already exists, use its current password.

### 3. Point VS Code to Connector/J

1. In VS Code, open the **project folder** with `src`, `assets`, and `database` inside it.
2. In [`.vscode/launch.json`](.vscode/launch.json#L12), find **UPDATE HERE**. On **line 13**, replace the quoted path under `classPaths` with the full path to your Connector/J JAR. Keep the quotes and use forward slashes.

   - macOS example — `"/Users/your-name/Downloads/mysql-connector-j-9.1.0.jar"`
   - Windows example — `"C:/Users/your-name/Downloads/mysql-connector-j-9.1.0.jar"`

### 4. Launch and sign in

1. Open **Run and Debug**, choose **EMS Sign In**, and start it. This runs [`SignInWindow.java`](src/ems/ui/SignInWindow.java), the app’s entry point.
2. At the **VS Code prompt**, enter your local MySQL password for `ems_app`.
3. In the **app sign-in window**, use one of these seeded demo logins:

   | Role | Username | Demo password |
   | --- | --- | --- |
   | HR administrator | `demo_hr` | `admin` |
   | General employee | `demo_employee` | `employee` |

All seeded general employee accounts use the password `employee`, and all seeded HR administrator accounts use `admin`. Employees who activate a new account choose their own password.

The default connection is **`localhost:3306/EMS`**. If your server uses another port or database name, set `EMS_DB_URL` in the launch configuration. If you rename the database, use that name consistently in the SQL scripts and JDBC URL.

## Try a workflow

- **General employee:** Open My Profile with employee ID **2**, then try My Pay History, New Hires, or Employee Directory.
- **HR administrator:** Use Find Employees, Add Employee, Salary Increase, or HR Reports.
- **New account activation:** HR adds an employee and gives them the generated employee ID and one-time activation code. From the sign-in screen, the employee selects **Activate Account** and enters both values to create a username and password. HR can reissue a code through **Find Employees → Issue Activation Code**. Codes expire after seven days or when used.

## If the app doesn’t start

| What to check | What to do |
| --- | --- |
| VS Code flags `getFirst()` or `getLast()` | Select a **JDK 21 or later** for the project. |
| JDBC driver or “No suitable driver” error | Check that the quoted path in `launch.json` points to the downloaded Connector/J `.jar` file. |
| Connection refused or unknown database | Check that MySQL is running and that DBeaver can connect to `localhost:3306` and see `EMS`. |
| MySQL access denied | Use the **`ems_app` MySQL password** at the VS Code prompt and verify that the grants script ran. |

## Project folders

| Folder | Contents |
| --- | --- |
| [`src/`](src) | Java source organized by UI, authentication, employee management, payroll, and database access |
| [`database/`](database) | Three SQL setup scripts |
| [`assets/`](assets) | Example logos used by the app |
| [`.vscode/`](.vscode) | VS Code launch configuration |
| [`project_file/`](project_file) | Final SDD, diagrams, assignment brief, and milestone document |
