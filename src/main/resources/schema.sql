-- Create Cars table
CREATE TABLE IF NOT EXISTS cars (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    model VARCHAR(255) NOT NULL,
    year VARCHAR(4) NOT NULL,
    engine VARCHAR(255) NOT NULL,
    daily_rate DECIMAL(10, 2) NOT NULL
);

-- Create Bookings table
CREATE TABLE IF NOT EXISTS bookings (
    id INTEGER PRIMARY KEY AUTOINCREMENT,
    car_id INTEGER NOT NULL,
    customer_name VARCHAR(255) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    total_price DECIMAL(10, 2) NOT NULL,
    status VARCHAR(50) NOT NULL,
    FOREIGN KEY (car_id) REFERENCES cars(id)
);

-- Bilarna läggs in av DataInitializer, samma lista för webben och skrivbordet

