package com.scaler.bookMyShow.DTOs;

import com.scaler.bookMyShow.Model.User;

public record UserView(int id, String name, boolean guest) {
    public static UserView of(User user) {
        return new UserView(user.getId(), user.getName(), user.isGuest());
    }
}
