package com.project.network;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.project.models.Product;
import com.project.models.ProductImageDeserializer;
import com.project.models.ProductSizeDeserializer;
import com.project.models.Order;
import com.project.models.PaymentDeserializer;
import com.project.muse_android.BuildConfig;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.logging.HttpLoggingInterceptor;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

public class HomeApiClient {
    private static final String BASE_URL = "https://server-testing-ymn9.onrender.com";
    private static Retrofit retrofit = null;
    private static CatalogApiService catalogApiService;

    public static boolean usesVinmarkCatalog() {
        return !BuildConfig.CATALOG_BASE_URL.isEmpty();
    }

    public static String catalogAuthorization(android.content.Context context) {
        if (!usesVinmarkCatalog()) return null;
        String token = new com.project.utils.SessionManager(context).getVinmarkToken();
        return token == null ? null : "Bearer " + token;
    }

    public static boolean isVinmarkProduct(String productId) {
        return usesVinmarkCatalog() && productId != null && productId.matches("[0-9]+");
    }

    public static synchronized CatalogApiService getCatalogApiService() {
        if (catalogApiService == null) {
            initializeRetrofit();
            Retrofit catalogRetrofit = usesVinmarkCatalog()
                    ? retrofit.newBuilder().baseUrl(BuildConfig.CATALOG_BASE_URL)
                            .client(new OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS)
                                    .retryOnConnectionFailure(false).build())
                            .build()
                    : retrofit;
            catalogApiService = catalogRetrofit.create(CatalogApiService.class);
        }
        return catalogApiService;
    }

    public static HomeApiService getHomeApiService() {
        initializeRetrofit();
        return retrofit.create(HomeApiService.class);
    }

    public static ApiService getApiService() {
        initializeRetrofit();
        return retrofit.create(ApiService.class);
    }

    private static void initializeRetrofit() {
        if (retrofit == null) {
            HttpLoggingInterceptor loggingInterceptor = new HttpLoggingInterceptor();
            loggingInterceptor.setLevel(HttpLoggingInterceptor.Level.BODY);

            OkHttpClient okHttpClient = new OkHttpClient.Builder()
                    .addInterceptor(loggingInterceptor)
                    .connectTimeout(30, TimeUnit.SECONDS)
                    .readTimeout(30, TimeUnit.SECONDS)
                    .writeTimeout(30, TimeUnit.SECONDS)
                    .build();

            Gson gson = new GsonBuilder()
                    .registerTypeAdapter(Product.ProductSize.class, new ProductSizeDeserializer())
                    .registerTypeAdapter(Product.ProductImage.class, new ProductImageDeserializer())
                    .registerTypeAdapter(Order.Payment.class, new PaymentDeserializer())
                    .setLenient()
                    .create();


            retrofit = new Retrofit.Builder()
                    .baseUrl(BASE_URL)
                    .client(okHttpClient)
                    .addConverterFactory(GsonConverterFactory.create(gson))
                    .build();
        }
    }
}
