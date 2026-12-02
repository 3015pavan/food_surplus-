$ErrorActionPreference = 'Stop'
$baseUrl = 'http://localhost:8080'
$suffix = [DateTimeOffset]::UtcNow.ToUnixTimeMilliseconds()
$restaurantEmail = "restaurant-$suffix@example.test"
$customerEmail = "customer-$suffix@example.test"
$restaurantPassword = 'RestaurantPass123!'
$customerPassword = 'CustomerPass123!'

function Invoke-JsonApi($method, $url, $body, $headers) {
    $parameters = @{
        Method = $method
        Uri = $url
        UseBasicParsing = $true
        TimeoutSec = 20
    }
    if ($null -ne $body) {
        $parameters.Body = $body | ConvertTo-Json -Depth 10 -Compress
        $parameters.ContentType = 'application/json'
    }
    if ($null -ne $headers) {
        $parameters.Headers = $headers
    }
    return Invoke-RestMethod @parameters
}

$restaurant = Invoke-JsonApi 'Post' "$baseUrl/api/auth/register" @{
    name = 'Smoke Restaurant'
    email = $restaurantEmail
    password = $restaurantPassword
    role = 'RESTAURANT'
    city = 'Pune'
    restaurantName = 'Smoke Kitchen'
    address = '1 Test Street'
} $null
$customer = Invoke-JsonApi 'Post' "$baseUrl/api/auth/register" @{
    name = 'Smoke Customer'
    email = $customerEmail
    password = $customerPassword
    role = 'CUSTOMER'
    city = 'Pune'
} $null

$restaurantLogin = Invoke-JsonApi 'Post' "$baseUrl/api/auth/login" @{
    email = $restaurantEmail
    password = $restaurantPassword
} $null
$customerLogin = Invoke-JsonApi 'Post' "$baseUrl/api/auth/login" @{
    email = $customerEmail
    password = $customerPassword
} $null
$restaurantHeaders = @{ Authorization = "Bearer $($restaurantLogin.token)" }
$customerHeaders = @{ Authorization = "Bearer $($customerLogin.token)" }

$offer = Invoke-JsonApi 'Post' "$baseUrl/api/offers" @{
    title = 'Smoke Test Meal'
    description = 'Surplus meal for the local integration smoke test'
    originalPrice = 12.50
    discountedPrice = 5.00
    quantityAvailable = 5
    pickupStart = '2099-12-30T12:00:00'
    pickupEnd = '2099-12-30T18:00:00'
    city = 'Pune'
    latitude = 18.5204
    longitude = 73.8567
} $restaurantHeaders

$offers = Invoke-JsonApi 'Get' "$baseUrl/api/offers?city=Pune" $null $null
if (-not ($offers.content | Where-Object { $_.id -eq $offer.id })) {
    throw 'The newly created offer was not returned by the public offer listing.'
}

$reservation = Invoke-JsonApi 'Post' "$baseUrl/api/reservations" @{
    offerId = $offer.id
    quantity = 1
} $customerHeaders
if ($reservation.pickupCode -notmatch '^\d{6}$') {
    throw 'The reservation did not return a six-digit pickup code.'
}

$collected = Invoke-JsonApi 'Post' "$baseUrl/api/reservations/$($reservation.id)/collect" @{
    pickupCode = $reservation.pickupCode
} $restaurantHeaders
$remainingOffer = Invoke-JsonApi 'Get' "$baseUrl/api/offers/$($offer.id)" $null $null
$customerReservations = Invoke-JsonApi 'Get' "$baseUrl/api/reservations/mine" $null $customerHeaders
$storedReservation = $customerReservations | Where-Object { $_.id -eq $reservation.id } | Select-Object -First 1
if ($remainingOffer.quantityAvailable -ne 4 -or $collected.status -ne 'COLLECTED' -or $storedReservation.status -ne 'COLLECTED') {
    throw 'Smoke test assertions failed for stock or reservation collection status.'
}

$adminEmail = if ($env:ADMIN_EMAIL) { $env:ADMIN_EMAIL } else { 'admin@foodrescue.local' }
$adminPassword = if ($env:ADMIN_PASSWORD) { $env:ADMIN_PASSWORD } else { 'admin12345' }
$adminLogin = Invoke-JsonApi 'Post' "$baseUrl/api/auth/login" @{
    email = $adminEmail
    password = $adminPassword
} $null
$adminHeaders = @{ Authorization = "Bearer $($adminLogin.token)" }
$minimumCollected = 1
& curl.exe --silent --fail --max-time 2 'http://localhost:8085/actuator/health' *> $null
if ($LASTEXITCODE -eq 0) {
    $event = @{
        eventId = [Guid]::NewGuid().ToString()
        type = 'ReservationCollected'
        occurredAt = [DateTimeOffset]::UtcNow.ToString('o')
        payload = @{
            reservationId = [Guid]::NewGuid().ToString()
            offerId = [Guid]::NewGuid().ToString()
            customerId = $customer.id
            restaurantId = $restaurant.id
            restaurantName = 'Smoke Kitchen'
            quantity = 2
        }
    }
    Invoke-JsonApi 'Post' 'http://localhost:8085/api/analytics/internal/dev/events' $event $null | Out-Null
    $minimumCollected = 2
}
$deadline = [DateTime]::UtcNow.AddSeconds(60)
do {
    $analytics = Invoke-JsonApi 'Get' "$baseUrl/api/analytics/summary" $null $adminHeaders
    if ($analytics.mealsCollected -ge $minimumCollected) {
        break
    }
    Start-Sleep -Seconds 1
} while ([DateTime]::UtcNow -lt $deadline)
if ($analytics.mealsCollected -lt $minimumCollected) {
    throw 'Analytics event did not reach the summary before the timeout.'
}

Write-Output 'Smoke test passed.'
Write-Output "Offer stock remaining: $($remainingOffer.quantityAvailable)"
Write-Output "Reservation status: $($collected.status)"
Write-Output "Analytics collected meals: $($analytics.mealsCollected); CO2 saved kg: $($analytics.co2SavedKg)"
