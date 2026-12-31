package com.gbetton.ramonage

import com.gbetton.ramonage.api.AbsencesApi
import com.gbetton.ramonage.api.AddressesApi
import com.gbetton.ramonage.api.AppointmentRequestsApi
import com.gbetton.ramonage.api.AppointmentsApi
import com.gbetton.ramonage.api.CallbackApi
import com.gbetton.ramonage.api.CustomerPagesApi
import com.gbetton.ramonage.api.CustomersApi
import com.gbetton.ramonage.api.DistancesApi
import com.gbetton.ramonage.api.FreeSlotsApi
import com.gbetton.ramonage.api.InstanceApi
import com.gbetton.ramonage.api.PhonesApi
import com.gbetton.ramonage.api.PlanningApi
import com.gbetton.ramonage.api.RouteApi
import com.gbetton.ramonage.api.ServiceDurationsApi
import com.gbetton.ramonage.api.SignInApi
import com.gbetton.ramonage.api.SignOutApi
import com.gbetton.ramonage.api.TravelsApi
import com.gbetton.ramonage.api.WorkingHoursApi
import com.gbetton.ramonage.core.network.ApiClient
import com.gbetton.ramonage.core.session.EncryptedFile
import com.gbetton.ramonage.core.session.SessionCookieJar
import com.gbetton.ramonage.feature.address.AddressesRepository
import com.gbetton.ramonage.feature.appointments.AppointmentsApis
import com.gbetton.ramonage.feature.appointments.AppointmentsRepository
import com.gbetton.ramonage.feature.appointments.FreeDaysRepository
import com.gbetton.ramonage.feature.appointments.TravelsRepository
import com.gbetton.ramonage.feature.callback.CallbackRequestsRepository
import com.gbetton.ramonage.feature.customers.CustomersRepository
import com.gbetton.ramonage.feature.phone.PhoneMessaging
import com.gbetton.ramonage.feature.phone.PhoneRepository
import com.gbetton.ramonage.feature.request.AppointmentRequestsRepository
import com.gbetton.ramonage.feature.route.DayRouteRepository
import com.gbetton.ramonage.feature.settings.ThemeRepository
import com.gbetton.ramonage.feature.signin.CredentialManagerGoogleAccounts
import com.gbetton.ramonage.feature.signin.GoogleAccounts
import com.gbetton.ramonage.feature.signin.GoogleServerCodes
import com.gbetton.ramonage.feature.signin.LastAdmin
import com.gbetton.ramonage.feature.signin.SessionRenewer
import com.gbetton.ramonage.feature.signin.SignInRepository
import com.gbetton.ramonage.feature.update.AppInstaller
import com.gbetton.ramonage.feature.update.GithubReleasesApi
import com.gbetton.ramonage.feature.update.UpdatesRepository
import retrofit2.Retrofit

/**
 * What the device keeps across launches.
 *
 * @param cookies the cookies of the back end.
 * @param lastAdmin the administrator last signed in.
 * @param themes the theme chosen by each administrator.
 * @param installation the Firebase installation ID that the back end knows.
 */
class KeptOnDevice(
    val cookies: SessionCookieJar,
    val lastAdmin: LastAdmin,
    val themes: ThemeRepository,
    val installation: EncryptedFile,
)

/**
 * Creates the objects shared by the screens, by hand: the app is small enough not to need a dependency injection
 * library.
 *
 * @param backendUrl the root URL of the Ramonage back end, ending with a slash.
 * @param kept what the device keeps across launches.
 * @param serverCodes gives the codes that sign the last administrator in again.
 * @param installer installs the updates of the app.
 * @param messaging registers the phone for the messages of the back end.
 * @param googleAccounts gives the Google ID tokens to sign in with.
 */
class AppContainer(
    backendUrl: String,
    private val kept: KeptOnDevice,
    private val serverCodes: GoogleServerCodes,
    private val installer: AppInstaller,
    private val messaging: PhoneMessaging,
    val googleAccounts: GoogleAccounts = CredentialManagerGoogleAccounts(BuildConfig.GOOGLE_CLIENT_ID),
) {
    private val cookies get() = kept.cookies
    private val lastAdmin get() = kept.lastAdmin
    val themeRepository: ThemeRepository get() = kept.themes

    /** For the sign-in, whose refusals are not a lost session: without the renewal, which uses it. */
    private val signInRetrofit: Retrofit by lazy { ApiClient.create(backendUrl, cookies) }

    private val retrofit: Retrofit by lazy {
        val renewer =
            SessionRenewer(
                signInRetrofit.create(InstanceApi::class.java),
                signInRetrofit.create(SignInApi::class.java),
                serverCodes,
                lastAdmin,
                cookies,
            )
        ApiClient.create(backendUrl, cookies, renewer)
    }

    val signInRepository: SignInRepository by lazy {
        SignInRepository(
            instanceApi = signInRetrofit.create(InstanceApi::class.java),
            signInApi = signInRetrofit.create(SignInApi::class.java),
            signOutApi = signInRetrofit.create(SignOutApi::class.java),
            cookies = cookies,
            lastAdmin = lastAdmin,
        )
    }

    val phoneRepository: PhoneRepository by lazy {
        PhoneRepository(
            phonesApi = retrofit.create(PhonesApi::class.java),
            signOutPhonesApi = signInRetrofit.create(PhonesApi::class.java),
            messaging = messaging,
            installation = kept.installation,
            lastAdmin = lastAdmin,
        )
    }

    val customersRepository: CustomersRepository by lazy {
        CustomersRepository(retrofit.create(CustomersApi::class.java), retrofit.create(CustomerPagesApi::class.java))
    }

    val addressesRepository: AddressesRepository by lazy {
        AddressesRepository(retrofit.create(AddressesApi::class.java))
    }

    val appointmentsRepository: AppointmentsRepository by lazy {
        AppointmentsRepository(
            AppointmentsApis(
                appointments = retrofit.create(AppointmentsApi::class.java),
                workingHours = retrofit.create(WorkingHoursApi::class.java),
                absences = retrofit.create(AbsencesApi::class.java),
                distances = retrofit.create(DistancesApi::class.java),
                planning = retrofit.create(PlanningApi::class.java),
                serviceDurations = retrofit.create(ServiceDurationsApi::class.java),
            ),
        )
    }

    val travelsRepository: TravelsRepository by lazy {
        TravelsRepository(retrofit.create(TravelsApi::class.java), retrofit.create(PlanningApi::class.java))
    }

    val freeDaysRepository: FreeDaysRepository by lazy {
        FreeDaysRepository(retrofit.create(FreeSlotsApi::class.java))
    }

    val callbackRequestsRepository: CallbackRequestsRepository by lazy {
        CallbackRequestsRepository(retrofit.create(CallbackApi::class.java))
    }

    val appointmentRequestsRepository: AppointmentRequestsRepository by lazy {
        AppointmentRequestsRepository(retrofit.create(AppointmentRequestsApi::class.java))
    }

    val dayRouteRepository: DayRouteRepository by lazy { DayRouteRepository(retrofit.create(RouteApi::class.java)) }

    val updatesRepository: UpdatesRepository by lazy {
        UpdatesRepository(GithubReleasesApi.create(), installer, BuildConfig.UPDATE_RELEASE)
    }
}
