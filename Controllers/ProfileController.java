package Controllers;

import Common.http.HttpRequest;
import Common.http.HttpResponse;
import Common.http.JsonUtil;
import DTOs.UserDTO;
import Requests.UpdateProfileRequest;
import Responses.ApiResponse;
import Services.UserService;

public class ProfileController {

    private final UserService userService;

    public ProfileController(UserService userService) {
        this.userService = userService;
    }

    public HttpResponse profile(String userId) {
        UserDTO user = userService.findById(userId);
        return HttpResponse.json(200, new ApiResponse<>(true, user, "Perfil carregado"));
    }

    public HttpResponse updateProfile(HttpRequest request, String userId) {
        UpdateProfileRequest payload = JsonUtil.fromJson(request.body(), UpdateProfileRequest.class);
        UserDTO user = userService.updateProfile(userId, payload);
        return HttpResponse.json(200, new ApiResponse<>(true, user, "Perfil atualizado com sucesso"));
    }
}
