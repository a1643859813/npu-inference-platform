/*package com.example.demo.repository;

import com.example.demo.entity.User;
import org.springframework.stereotype.Repository;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

@Repository
public class UserRepository {

    private static Map<Integer, User> database = new HashMap<>();

    private Long nextId = 1;

    public  UserRepository(){
        database.put(1,new User(1,"张三","java后端学习者"));
        database.put(2,new User(2,"李四","AI Agent学习者"));

        nextId = 3;;
    }
    public  User findById(Integer id){
        return database.get(id);
    }
    public List<User> findAll() {
        return new ArrayList<>(database.values());
    }
    public void deleteById(Integer id)
    { database.remove(id); }
    public  User save(User user){
        user.setId(nextId);
        database.put(nextId,user);
        nextId++;

        return user;
    }
}
*/