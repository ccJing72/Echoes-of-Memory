CREATE UNIQUE INDEX ux_records_id_user_id ON records (id, user_id);
CREATE UNIQUE INDEX ux_files_id_user_id ON files (id, user_id);
CREATE UNIQUE INDEX ux_locations_id_user_id ON locations (id, user_id);

ALTER TABLE record_files
  ADD CONSTRAINT fk_record_files_record_user
  FOREIGN KEY (record_id, user_id) REFERENCES records (id, user_id);

ALTER TABLE record_files
  ADD CONSTRAINT fk_record_files_file_user
  FOREIGN KEY (file_id, user_id) REFERENCES files (id, user_id);

ALTER TABLE records
  ADD CONSTRAINT fk_records_location_user
  FOREIGN KEY (location_id, user_id) REFERENCES locations (id, user_id);
