package com.example.pikaroo.ui.products.network

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import com.example.pikaroo.common.money.Money
import com.example.pikaroo.common.money.MoneyTypeAdapter
import com.google.gson.GsonBuilder

object RetrofitClient {
    private const val BASE_URL = "https://gist.githubusercontent.com/"

    val gistService: GistService by lazy {
        val gson = GsonBuilder().registerTypeAdapter(Money::class.java, MoneyTypeAdapter()).create()
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
            .create(GistService::class.java)
    }
}
