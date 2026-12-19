CREATE TABLE app_user (user_id text PRIMARY KEY, display_name text NOT NULL);
CREATE TABLE role_binding (
  user_id text REFERENCES app_user, role_name text NOT NULL, scope text NOT NULL,
  PRIMARY KEY(user_id,role_name,scope)
);
INSERT INTO app_user VALUES ('willie','Willie Zhang'),('steward','Demo Steward'),('admin','Demo Admin');
INSERT INTO role_binding VALUES ('willie','USER','FX'),('steward','DATA_STEWARD','CATALOG'),
  ('admin','SYSTEM_ADMIN','SYSTEM');
