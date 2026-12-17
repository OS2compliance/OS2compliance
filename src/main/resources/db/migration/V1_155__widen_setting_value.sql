-- Field visibility (COMPLY-427) stores the hidden field keys of a module as one comma separated setting,
-- which outgrows 255 characters as soon as most fields of a module are hidden.
ALTER TABLE settings MODIFY COLUMN setting_value TEXT NOT NULL;
