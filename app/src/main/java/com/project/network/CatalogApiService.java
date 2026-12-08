package com.project.network;

import com.project.models.Category;
import com.project.models.Product;
import com.project.models.VinmarkPayment;
import com.google.gson.JsonObject;

import java.util.List;

import retrofit2.Call;
import retrofit2.http.GET;
import retrofit2.http.Header;
import retrofit2.http.Headers;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.Body;
import retrofit2.http.POST;

public interface CatalogApiService {
    @Headers("Accept: application/json")
    @POST("api/mobile/login/google")
    Call<com.project.models.LoginResponse> googleSignIn(@Body com.project.models.GoogleLoginRequest request);

    @Headers("Accept: application/json")
    @POST("api/mobile/password/forgot")
    Call<JsonObject> requestPasswordReset(@Body JsonObject request);

    @Headers("Accept: application/json")
    @retrofit2.http.PATCH("api/mobile/addresses/{id}")
    Call<JsonObject> editAddress(@Header("Authorization") String authorization, @Path("id") long id,
                                  @Body JsonObject address);

    @Headers("Accept: application/json")
    @GET("api/banners")
    Call<List<com.project.models.Banner>> getBanners();

    @Headers("Accept: application/json")
    @POST("api/mobile/contact")
    Call<JsonObject> sendContact(@Body JsonObject data);

    @Headers("Accept: application/json")
    @POST("api/mobile/orders/{id}/cancel")
    Call<JsonObject> cancelOrder(@retrofit2.http.Header("Authorization") String authorization, @Path("id") String id);

    @Headers("Accept: application/json")
    @GET("api/mobile/reviews/product/{id}")
    Call<com.project.models.ReviewResponse> getProductReviews(@Path("id") String id);

    @Headers("Accept: application/json")
    @GET("api/mobile/reviews/mine")
    Call<com.project.models.ReviewResponse> getMyReviews(@retrofit2.http.Header("Authorization") String authorization);

    @Headers("Accept: application/json")
    @POST("api/mobile/reviews")
    Call<JsonObject> submitReview(@retrofit2.http.Header("Authorization") String authorization, @Body JsonObject review);

    @Headers("Accept: application/json")
    @GET("api/mobile/wishlist")
    Call<List<Product>> getWishlist(@retrofit2.http.Header("Authorization") String authorization);

    @Headers("Accept: application/json")
    @retrofit2.http.PUT("api/mobile/wishlist/{id}")
    Call<com.project.models.WishlistResponse> addToWishlist(
            @retrofit2.http.Header("Authorization") String authorization, @Path("id") String id);

    @Headers("Accept: application/json")
    @retrofit2.http.DELETE("api/mobile/wishlist/{id}")
    Call<com.project.models.WishlistResponse> removeFromWishlist(
            @retrofit2.http.Header("Authorization") String authorization, @Path("id") String id);

    @Headers("Accept: application/json")
    @GET("api/mobile/addresses")
    Call<List<com.project.models.VinmarkAddress>> getAddresses(@retrofit2.http.Header("Authorization") String authorization);

    @Headers("Accept: application/json")
    @POST("api/mobile/addresses")
    Call<JsonObject> addAddress(@retrofit2.http.Header("Authorization") String authorization, @Body JsonObject address);

    @Headers("Accept: application/json")
    @retrofit2.http.PUT("api/mobile/addresses/{id}")
    Call<JsonObject> setDefaultAddress(@retrofit2.http.Header("Authorization") String authorization, @Path("id") long id);

    @Headers("Accept: application/json")
    @retrofit2.http.DELETE("api/mobile/addresses/{id}")
    Call<JsonObject> deleteAddress(@retrofit2.http.Header("Authorization") String authorization, @Path("id") long id);

    @Headers("Accept: application/json")
    @GET("api/mobile/profile")
    Call<com.project.models.User> getProfile(@retrofit2.http.Header("Authorization") String authorization);

    @Headers("Accept: application/json")
    @retrofit2.http.Multipart
    @POST("api/mobile/profile")
    Call<com.project.models.User> updateProfile(
            @retrofit2.http.Header("Authorization") String authorization,
            @retrofit2.http.Part("ltn__name") okhttp3.RequestBody name,
            @retrofit2.http.Part("ltn__phonenumber") okhttp3.RequestBody phone,
            @retrofit2.http.Part("ltn__address") okhttp3.RequestBody address,
            @retrofit2.http.Part okhttp3.MultipartBody.Part avatar);

    @Headers("Accept: application/json")
    @POST("api/mobile/password")
    Call<JsonObject> changePassword(@retrofit2.http.Header("Authorization") String authorization, @Body JsonObject data);

    @Headers("Accept: application/json")
    @POST("api/mobile/orders")
    Call<VinmarkPayment> placeOrder(@Header("Authorization") String authorization, @Body JsonObject order);

    @POST("api/mobile/promotions/quote")
    Call<com.project.models.VinmarkPromotionQuote> promotionsQuote(
            @Header("Authorization") String authorization, @Body JsonObject cart);

    @Headers("Accept: application/json")
    @GET("api/mobile/orders/{id}/payment")
    Call<VinmarkPayment> getOrderPayment(@Header("Authorization") String authorization, @Path("id") String orderId);

    @Headers("Accept: application/json")
    @POST("api/mobile/orders/{id}/payment/renew")
    Call<VinmarkPayment> renewOrderPayment(@Header("Authorization") String authorization, @Path("id") String orderId);

    @Headers("Accept: application/json")
    @GET("api/mobile/orders")
    Call<List<com.project.models.Order>> getOrders(@retrofit2.http.Header("Authorization") String authorization);

    @Headers("Accept: application/json")
    @GET("api/mobile/cart")
    Call<JsonObject> getCart(@retrofit2.http.Header("Authorization") String authorization);

    @Headers("Accept: application/json")
    @retrofit2.http.PUT("api/mobile/cart")
    Call<JsonObject> updateCart(@retrofit2.http.Header("Authorization") String authorization, @Body JsonObject cart);

    @Headers("Accept: application/json")
    @POST("api/mobile/login")
    Call<com.project.models.LoginResponse> login(@Body com.project.models.LoginRequest credentials);

    @Headers("Accept: application/json")
    @POST("api/mobile/register")
    Call<com.project.models.RegisterResponse> register(@Body JsonObject credentials);

    @Headers("Accept: application/json")
    @GET("api/categories")
    Call<List<Category>> getCategories();

    @Headers("Accept: application/json")
    @GET("api/products")
    Call<List<Product>> searchProducts(@Query("q") String query);

    @Headers("Accept: application/json")
    @GET("api/products")
    Call<List<Product>> searchProducts(@Query("q") String query,
            @retrofit2.http.Header("Authorization") String authorization);

    @Headers("Accept: application/json")
    @GET("api/products/{id}")
    Call<Product> getProductDetail(@Path("id") String productId);
}
