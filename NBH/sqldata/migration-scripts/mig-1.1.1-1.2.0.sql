-- Migration script to add DSGVO attributes show_address, show_email, and show_phone_number columns to MEMBERS table

ALTER TABLE MEMBERS
    ADD COLUMN show_address BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN show_email BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN show_phone_number BOOLEAN NOT NULL DEFAULT FALSE;


-- Migration to add second SysAdmin - we use ID 3 as ID 2 is already taken for Sozialkonto

insert into members
(member_nmbr,      first_name, last_name,    birthdate, street, number, zip, city, email,                       is_imported_member, is_system_account, created_by_id, version, joining_date) values
(          3, 'Administrator2', 'System', '2000-01-01', '-',    '-',    '-',  '-', 'sysadmin2.ma@nabahilfe.eu', TRUE,               TRUE,              1,             0,      '2020-01-01');
