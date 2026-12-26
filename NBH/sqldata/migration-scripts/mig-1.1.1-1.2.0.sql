-- Migration script to add DSGVO attributes show_address, show_email, and show_phone_number columns to MEMBERS table

ALTER TABLE MEMBERS
    ADD COLUMN show_address BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN show_email BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN show_phone_number BOOLEAN NOT NULL DEFAULT FALSE;

