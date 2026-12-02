-- Photo du produit, stockée dans Garage sous images/<image_id> (null : pas de photo)
ALTER TABLE product ADD COLUMN image_id varchar(100);
