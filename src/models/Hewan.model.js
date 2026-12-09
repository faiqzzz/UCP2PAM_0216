const { DataTypes } = require('sequelize');
const sequelize = require('../config/database');

const Hewan = sequelize.define('Hewan', {
  id: {
    type: DataTypes.INTEGER,
    autoIncrement: true,
    primaryKey: true
  },
  nama: {
    type: DataTypes.STRING,
    allowNull: false
  },
  jenis: {
    type: DataTypes.STRING,
    allowNull: false
  },
  tanggal_lahir: {
    type: DataTypes.DATEONLY,
    allowNull: true
  },
  harga: {
    type: DataTypes.INTEGER,
    allowNull: false
  },
  status: {
    type: DataTypes.ENUM('tersedia', 'terjual'),
    defaultValue: 'tersedia'
  }
});

module.exports = Hewan;