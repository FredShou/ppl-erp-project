ALTER TABLE base_process_vocabulary
    ADD COLUMN standard_time_id BIGINT NULL,
    DROP INDEX uk_process_vocabulary_type_description,
    ADD UNIQUE INDEX uk_process_vocabulary_assignment
        (process_type, process_group, standard_time_id, machine_type, fabric_level, process_grade),
    ADD INDEX ix_process_vocabulary_standard_time (standard_time_id),
    ADD CONSTRAINT fk_process_vocabulary_standard_time
        FOREIGN KEY (standard_time_id) REFERENCES base_standard_time (id);
