package com.eitms.dao;

import com.eitms.config.DatabaseConnectionProvider;
import com.eitms.model.NotificationItem;
import java.sql.*;
import java.util.*;

/** Recipient-scoped access to the existing in-app notification table. */
public final class NotificationDao {
    private final DatabaseConnectionProvider connections;
    public NotificationDao(DatabaseConnectionProvider connections){this.connections=connections;}
    public long unreadCount(long userId)throws SQLException{
        try(Connection c=connections.getConnection();PreparedStatement p=c.prepareStatement(
                "SELECT COUNT(*) FROM notifications WHERE recipient_user_id=? AND read_at IS NULL")){
            p.setLong(1,userId);try(ResultSet r=p.executeQuery()){r.next();return r.getLong(1);}}
    }
    public List<NotificationItem> page(long userId,boolean unreadOnly,int page,int size)throws SQLException{
        String sql="SELECT n.notification_id,n.ticket_id,t.ticket_number,n.notification_type,n.title,n.message,"+
                "n.created_at,n.read_at FROM notifications n LEFT JOIN tickets t ON t.ticket_id=n.ticket_id "+
                "WHERE n.recipient_user_id=? AND (?=FALSE OR n.read_at IS NULL) "+
                "ORDER BY n.created_at DESC,n.notification_id DESC LIMIT ? OFFSET ?";
        List<NotificationItem> rows=new ArrayList<>();
        try(Connection c=connections.getConnection();PreparedStatement p=c.prepareStatement(sql)){
            p.setLong(1,userId);p.setBoolean(2,unreadOnly);p.setInt(3,size);p.setInt(4,(page-1)*size);
            try(ResultSet r=p.executeQuery()){while(r.next()){
                long tid=r.getLong("ticket_id");Long ticket=r.wasNull()?null:tid;
                Timestamp created=r.getTimestamp("created_at"),read=r.getTimestamp("read_at");
                rows.add(new NotificationItem(r.getLong("notification_id"),ticket,r.getString("ticket_number"),
                        r.getString("notification_type"),r.getString("title"),r.getString("message"),
                        created==null?null:created.toInstant(),read==null?null:read.toInstant()));
            }}
        }return List.copyOf(rows);
    }
    public long count(long userId,boolean unreadOnly)throws SQLException{
        try(Connection c=connections.getConnection();PreparedStatement p=c.prepareStatement(
                "SELECT COUNT(*) FROM notifications WHERE recipient_user_id=? AND (?=FALSE OR read_at IS NULL)")){
            p.setLong(1,userId);p.setBoolean(2,unreadOnly);try(ResultSet r=p.executeQuery()){r.next();return r.getLong(1);}}
    }
    public boolean markRead(long userId,long notificationId)throws SQLException{
        try(Connection c=connections.getConnection();PreparedStatement p=c.prepareStatement(
                "UPDATE notifications SET read_at=UTC_TIMESTAMP(6) WHERE notification_id=? AND recipient_user_id=? AND read_at IS NULL")){
            p.setLong(1,notificationId);p.setLong(2,userId);return p.executeUpdate()==1;}
    }
    public int markAllRead(long userId)throws SQLException{
        try(Connection c=connections.getConnection();PreparedStatement p=c.prepareStatement(
                "UPDATE notifications SET read_at=UTC_TIMESTAMP(6) WHERE recipient_user_id=? AND read_at IS NULL")){
            p.setLong(1,userId);return p.executeUpdate();}
    }
}
