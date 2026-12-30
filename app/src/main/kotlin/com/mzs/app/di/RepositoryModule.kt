package com.mzs.app.di

import com.mzs.app.data.local.RecentMoviesDatabase
import com.mzs.app.data.repository.AppConfigRepositoryImpl
import com.mzs.app.data.repository.AuthRepositoryImpl
import com.mzs.app.data.repository.CallRepositoryImpl
import com.mzs.app.data.repository.ChatRepositoryImpl
import com.mzs.app.data.repository.MovieRepositoryImpl
import com.mzs.app.data.repository.MusicRepositoryImpl
import com.mzs.app.data.repository.ProfileRepositoryImpl
import com.mzs.app.data.repository.PushRepositoryImpl
import com.mzs.app.data.repository.RoomRepositoryImpl
import com.mzs.app.domain.repository.AppConfigRepository
import com.mzs.app.domain.repository.AuthRepository
import com.mzs.app.domain.repository.CallRepository
import com.mzs.app.domain.repository.ChatRepository
import com.mzs.app.domain.repository.LocalMovieRepository
import com.mzs.app.domain.repository.MovieRepository
import com.mzs.app.domain.repository.MusicRepository
import com.mzs.app.domain.repository.ProfileRepository
import com.mzs.app.domain.repository.PushRepository
import com.mzs.app.domain.repository.RoomRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAppConfigRepository(
        impl: AppConfigRepositoryImpl,
    ): AppConfigRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: AuthRepositoryImpl,
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindRoomRepository(
        impl: RoomRepositoryImpl,
    ): RoomRepository

    @Binds
    @Singleton
    abstract fun bindProfileRepository(
        impl: ProfileRepositoryImpl,
    ): ProfileRepository

    @Binds
    @Singleton
    abstract fun bindChatRepository(
        impl: ChatRepositoryImpl,
    ): ChatRepository

    @Binds
    @Singleton
    abstract fun bindMusicRepository(
        impl: MusicRepositoryImpl,
    ): MusicRepository

    @Binds
    @Singleton
    abstract fun bindMovieRepository(
        impl: MovieRepositoryImpl,
    ): MovieRepository

    @Binds
    @Singleton
    abstract fun bindLocalMovieRepository(
        impl: RecentMoviesDatabase,
    ): LocalMovieRepository

    @Binds
    @Singleton
    abstract fun bindCallRepository(
        impl: CallRepositoryImpl,
    ): CallRepository

    @Binds
    @Singleton
    abstract fun bindPushRepository(
        impl: PushRepositoryImpl,
    ): PushRepository
}
