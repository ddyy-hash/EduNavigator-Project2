package edu.navigator.persistence;

import java.util.List;

final class DerbySchema {
    private DerbySchema() { }

    static final List<String> TABLES = List.of(
        """
        CREATE TABLE courses (
          id VARCHAR(100) PRIMARY KEY, title VARCHAR(300) NOT NULL, title_zh VARCHAR(300) NOT NULL
        )
        """,
        """
        CREATE TABLE points (
          course_id VARCHAR(100) REFERENCES courses(id), id VARCHAR(100), position INTEGER NOT NULL,
          title VARCHAR(300) NOT NULL, title_zh VARCHAR(300) NOT NULL,
          description CLOB NOT NULL, description_zh CLOB NOT NULL, PRIMARY KEY (course_id, id)
        )
        """,
        """
        CREATE TABLE accounts (
          id VARCHAR(100) PRIMARY KEY, username VARCHAR(20) NOT NULL, username_key VARCHAR(20) NOT NULL UNIQUE,
          display_name VARCHAR(300) NOT NULL, account_role VARCHAR(20) NOT NULL,
          password_hash VARCHAR(512) NOT NULL, salt VARCHAR(512) NOT NULL
        )
        """,
        """
        CREATE TABLE attempts (
          seq BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, course_id VARCHAR(100) NOT NULL,
          point_id VARCHAR(100) NOT NULL, correct BOOLEAN NOT NULL, attempted_at TIMESTAMP NOT NULL,
          student_id VARCHAR(100) NOT NULL
        )
        """,
        """
        CREATE TABLE plans (
          id VARCHAR(100) PRIMARY KEY, course_id VARCHAR(100) NOT NULL,
          target_date DATE NOT NULL, minutes_per_day INTEGER NOT NULL CHECK (minutes_per_day BETWEEN 5 AND 480),
          completed BOOLEAN NOT NULL
        )
        """,
        """
        CREATE TABLE plan_points (
          plan_id VARCHAR(100) REFERENCES plans(id), point_id VARCHAR(100), PRIMARY KEY (plan_id, point_id)
        )
        """,
        """
        CREATE TABLE tutor_history (
          seq BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, id VARCHAR(100) NOT NULL UNIQUE,
          provider VARCHAR(100) NOT NULL, model_name VARCHAR(100) NOT NULL, course_id VARCHAR(100) NOT NULL,
          purpose VARCHAR(100) NOT NULL, question CLOB NOT NULL, answer CLOB NOT NULL, created_at TIMESTAMP NOT NULL
        )
        """,
        """
        CREATE TABLE questions (
          id VARCHAR(100) PRIMARY KEY, course_id VARCHAR(100) NOT NULL, point_id VARCHAR(100) NOT NULL,
          kind VARCHAR(40) NOT NULL, prompt CLOB NOT NULL, difficulty VARCHAR(20) NOT NULL,
          explanation CLOB, choices CLOB NOT NULL, correct_index INTEGER, true_answer BOOLEAN,
          keywords CLOB NOT NULL, source_name VARCHAR(100) NOT NULL
        )
        """,
        """
        CREATE TABLE materials (
          id VARCHAR(100) PRIMARY KEY, course_id VARCHAR(100) NOT NULL, title VARCHAR(300) NOT NULL,
          file_name VARCHAR(300) NOT NULL, chunk_count INTEGER NOT NULL, imported_at TIMESTAMP NOT NULL
        )
        """,
        """
        CREATE TABLE passages (
          id VARCHAR(100) PRIMARY KEY, course_id VARCHAR(100) NOT NULL, document_id VARCHAR(100) NOT NULL,
          source_name VARCHAR(300) NOT NULL, position INTEGER NOT NULL, passage CLOB NOT NULL
        )
        """,
        """
        CREATE TABLE prerequisites (
          course_id VARCHAR(100), from_point VARCHAR(100), to_point VARCHAR(100),
          PRIMARY KEY (course_id, from_point, to_point), CHECK (from_point <> to_point)
        )
        """,
        """
        CREATE TABLE bootstrap_state (id INTEGER PRIMARY KEY CHECK (id = 1))
        """
    );
}

