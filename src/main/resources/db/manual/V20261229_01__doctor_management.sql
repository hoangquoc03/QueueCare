CREATE TABLE specialties (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    code VARCHAR(30) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    status VARCHAR(20) NOT NULL
);

CREATE TABLE doctors (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    account_id UUID UNIQUE REFERENCES accounts(id),
    doctor_code VARCHAR(30) NOT NULL UNIQUE,
    full_name VARCHAR(150) NOT NULL,
    date_of_birth DATE,
    gender VARCHAR(20),
    email VARCHAR(254),
    phone VARCHAR(30),
    avatar_url VARCHAR(500),
    license_number VARCHAR(100),
    qualification VARCHAR(150),
    experience_years INTEGER,
    biography TEXT,
    status VARCHAR(20) NOT NULL,
    CONSTRAINT ck_doctors_experience_nonnegative CHECK (experience_years IS NULL OR experience_years >= 0)
);

CREATE TABLE doctor_specialties (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    doctor_id UUID NOT NULL REFERENCES doctors(id),
    specialty_id UUID NOT NULL REFERENCES specialties(id),
    is_primary BOOLEAN NOT NULL,
    CONSTRAINT uk_doctor_specialties_doctor_specialty UNIQUE (doctor_id, specialty_id)
);

CREATE TABLE medical_services (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    code VARCHAR(30) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    duration_minutes INTEGER,
    base_price NUMERIC(12, 2),
    status VARCHAR(20) NOT NULL,
    CONSTRAINT ck_medical_services_duration_positive CHECK (duration_minutes IS NULL OR duration_minutes > 0),
    CONSTRAINT ck_medical_services_price_nonnegative CHECK (base_price IS NULL OR base_price >= 0)
);

CREATE TABLE service_specialties (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    service_id UUID NOT NULL REFERENCES medical_services(id),
    specialty_id UUID NOT NULL REFERENCES specialties(id),
    CONSTRAINT uk_service_specialties_service_specialty UNIQUE (service_id, specialty_id)
);

CREATE TABLE facility_services (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    facility_id UUID NOT NULL REFERENCES facilities(id),
    service_id UUID NOT NULL REFERENCES medical_services(id),
    price NUMERIC(12, 2),
    status VARCHAR(20) NOT NULL,
    CONSTRAINT uk_facility_services_facility_service UNIQUE (facility_id, service_id),
    CONSTRAINT ck_facility_services_price_nonnegative CHECK (price IS NULL OR price >= 0)
);

CREATE TABLE doctor_facilities (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    doctor_id UUID NOT NULL REFERENCES doctors(id),
    facility_id UUID NOT NULL REFERENCES facilities(id),
    department_id UUID NOT NULL REFERENCES departments(id),
    status VARCHAR(20) NOT NULL,
    start_date DATE NOT NULL,
    end_date DATE,
    CONSTRAINT ck_doctor_facilities_dates CHECK (end_date IS NULL OR end_date >= start_date)
);

CREATE TABLE doctor_services (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    doctor_id UUID NOT NULL REFERENCES doctors(id),
    facility_service_id UUID NOT NULL REFERENCES facility_services(id),
    status VARCHAR(20) NOT NULL,
    CONSTRAINT uk_doctor_services_doctor_facility_service UNIQUE (doctor_id, facility_service_id)
);

CREATE TABLE doctor_schedules (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    doctor_facility_id UUID NOT NULL REFERENCES doctor_facilities(id),
    department_id UUID NOT NULL REFERENCES departments(id),
    day_of_week SMALLINT NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL,
    effective_from DATE NOT NULL,
    effective_to DATE,
    max_patients INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL,
    CONSTRAINT ck_doctor_schedules_day_of_week CHECK (day_of_week BETWEEN 1 AND 7),
    CONSTRAINT ck_doctor_schedules_time_range CHECK (end_time > start_time),
    CONSTRAINT ck_doctor_schedules_date_range CHECK (effective_to IS NULL OR effective_to >= effective_from),
    CONSTRAINT ck_doctor_schedules_max_patients CHECK (max_patients > 0)
);

CREATE TABLE schedule_exceptions (
    id UUID PRIMARY KEY,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL,
    doctor_schedule_id UUID REFERENCES doctor_schedules(id),
    doctor_facility_id UUID NOT NULL REFERENCES doctor_facilities(id),
    exception_date DATE NOT NULL,
    start_time TIME,
    end_time TIME,
    exception_type VARCHAR(30) NOT NULL,
    reason VARCHAR(500),
    CONSTRAINT uk_schedule_exceptions_assignment_date_type
        UNIQUE (doctor_facility_id, exception_date, exception_type),
    CONSTRAINT ck_schedule_exceptions_time_range
        CHECK (start_time IS NULL OR end_time IS NULL OR end_time > start_time)
);

CREATE INDEX ix_doctors_status_name ON doctors(status, full_name);
CREATE INDEX ix_doctor_specialties_specialty ON doctor_specialties(specialty_id, doctor_id);
CREATE INDEX ix_service_specialties_specialty ON service_specialties(specialty_id, service_id);
CREATE INDEX ix_facility_services_service_status ON facility_services(service_id, status);
CREATE INDEX ix_doctor_facilities_facility_status ON doctor_facilities(facility_id, status);
CREATE INDEX ix_doctor_facilities_department ON doctor_facilities(department_id);
CREATE UNIQUE INDEX uk_doctor_facilities_active_assignment
    ON doctor_facilities(doctor_id, facility_id, department_id)
    WHERE status = 'ACTIVE';
CREATE INDEX ix_doctor_services_facility_service_status
    ON doctor_services(facility_service_id, status);
CREATE INDEX ix_doctor_schedules_facility_day_status
    ON doctor_schedules(doctor_facility_id, day_of_week, status);
CREATE INDEX ix_schedule_exceptions_date
    ON schedule_exceptions(exception_date, doctor_facility_id);
