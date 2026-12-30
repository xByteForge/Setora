
package com.byteforge.setorabackend.config;

import com.byteforge.setorabackend.appointment.*;
import com.byteforge.setorabackend.business.model.Business;
import com.byteforge.setorabackend.business.model.Category;
import com.byteforge.setorabackend.business.model.Location;
import com.byteforge.setorabackend.business.repository.BusinessRepository;
import com.byteforge.setorabackend.business.repository.CategoryRepository;
import com.byteforge.setorabackend.common.DateTimeInterval;
import com.byteforge.setorabackend.common.TimeInterval;
import com.byteforge.setorabackend.employees.model.*;
import com.byteforge.setorabackend.employees.repository.*;
import com.byteforge.setorabackend.review.*;
import com.byteforge.setorabackend.serviceItem.model.ServiceItem;
import com.byteforge.setorabackend.serviceItem.model.ServiceType;
import com.byteforge.setorabackend.serviceItem.repository.ServiceItemRepository;
import com.byteforge.setorabackend.serviceItem.repository.ServiceTypeRepository;
import com.byteforge.setorabackend.user.*;
import com.byteforge.setorabackend.user.dtos.CreateUserRequestDto;
import com.byteforge.setorabackend.user.dtos.UserResponseDto;
import java.math.BigDecimal;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Profile("!test")
@Slf4j
@Component
@RequiredArgsConstructor
public class DataSeeder implements CommandLineRunner {

    private static final ZoneId ZONE = ZoneId.of("Europe/Bucharest");

    private static final int TOTAL_BUSINESSES = 20;
    private static final int BUSINESSES_PER_LOCATION = 4;
    private static final int EMPLOYEES_PER_BUSINESS = 3;
    private static final int SERVICES_PER_BUSINESS = 5;
    private static final int REVIEWS_PER_BUSINESS = 8;

    private static final List<DayOfWeek> WORK_DAYS = List.of(
            DayOfWeek.MONDAY,
            DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY,
            DayOfWeek.FRIDAY);

    private static final Map<String, List<String>> CATEGORY_SERVICE_TYPES = Map.of(
            "Barbershop",
            List.of("Men's Haircut", "Beard Trim", "Hot Towel Shave", "Fade & Styling", "Hair Wash"),
            "Hair Salon",
            List.of("Women's Haircut", "Hair Coloring", "Balayage", "Blowout & Styling", "Hair Treatment"),
            "Nail Salon",
            List.of("Gel Manicure", "Classic Pedicure", "Nail Extensions", "Nail Art", "Nail Repair"),
            "Beauty Salon",
            List.of("Facial Treatment", "Eyebrow Shaping", "Eyelash Extensions", "Makeup", "Skin Treatment"),
            "Spa & Wellness",
            List.of("Swedish Massage", "Deep Tissue Massage", "Aromatherapy", "Body Scrub", "Hot Stone Massage"));

    private static final List<String> BUSINESS_NAMES = List.of(
            "Studio Armonia",
            "Beauty House",
            "Urban Barber",
            "The Nail Room",
            "Glow Studio",
            "Velvet Beauty",
            "Classic Cuts",
            "Aura Wellness",
            "Elite Studio",
            "Bloom Beauty",
            "Luna Beauty",
            "Bella Salon",
            "The Style Loft",
            "Pure Elegance",
            "Golden Touch",
            "Mirror Studio",
            "Serenity Spa",
            "Chic Corner",
            "The Beauty Lab",
            "Prime Look");

    private static final List<String> BUSINESS_CATEGORIES = List.of(
            "Hair Salon",
            "Beauty Salon",
            "Barbershop",
            "Nail Salon",
            "Beauty Salon",
            "Nail Salon",
            "Barbershop",
            "Spa & Wellness",
            "Hair Salon",
            "Spa & Wellness");

    private static final List<String> LOCATIONS = List.of(
            "Cluj-Napoca", "Bucuresti", "Brasov", "Sibiu", "Timisoara");

    private static final List<String> ADDRESSES = List.of(
            "Str. Memorandumului",
            "Calea Victoriei",
            "Str. Republicii",
            "Str. Nicolae Balcescu",
            "Piata Unirii");

    private static final List<String> POSTAL_CODES = List.of(
            "400114", "010061", "500030", "550159", "300085");

    private static final double[][] COORDINATES = {
            {46.7694, 23.5899},
            {44.4268, 26.1025},
            {45.6579, 25.6012},
            {45.7983, 24.1256},
            {45.7489, 21.2087}
    };

    private static final List<String> BUSINESS_DESCRIPTIONS = List.of(
            "A modern salon offering premium hair styling and professional treatments.",
            "Your destination for beauty treatments, skincare and relaxation.",
            "Professional grooming services with experienced barbers.",
            "Creative nail artistry and premium manicure services.",
            "A welcoming beauty studio focused on quality and customer experience.",
            "Relaxation and wellness treatments in a comfortable environment.",
            "Professional beauty services tailored to your individual needs.",
            "A contemporary studio combining quality products and experienced specialists.",
            "Personalized treatments delivered by a passionate team.",
            "Premium wellness experiences designed to help you unwind.");

    private static final List<String> FIRST_NAMES = List.of(
            "Maria", "Andrei", "Elena", "Alexandru", "Ioana",
            "Mihai", "Ana", "David", "Sofia", "Gabriel",
            "Irina", "Vlad", "Diana", "Matei", "Bianca",
            "Radu", "Cristina", "Paul", "Laura", "Stefan");

    private static final List<String> SURNAMES = List.of(
            "Popescu", "Ionescu", "Dumitru", "Stan", "Radu",
            "Marin", "Dobre", "Munteanu", "Constantin", "Georgescu",
            "Stoica", "Ilie", "Preda", "Tudor", "Nistor",
            "Florea", "Petrescu", "Moldovan", "Enache", "Lazar");

    private static final Map<String, BigDecimal> SERVICE_PRICES = Map.ofEntries(
            // Barbershop
            Map.entry("Men's Haircut", new BigDecimal("60.00")),
            Map.entry("Beard Trim", new BigDecimal("35.00")),
            Map.entry("Hot Towel Shave", new BigDecimal("50.00")),
            Map.entry("Fade & Styling", new BigDecimal("70.00")),
            Map.entry("Hair Wash", new BigDecimal("25.00")),

            // Hair Salon
            Map.entry("Women's Haircut", new BigDecimal("100.00")),
            Map.entry("Hair Coloring", new BigDecimal("250.00")),
            Map.entry("Balayage", new BigDecimal("450.00")),
            Map.entry("Blowout & Styling", new BigDecimal("80.00")),
            Map.entry("Hair Treatment", new BigDecimal("150.00")),

            // Nail Salon
            Map.entry("Gel Manicure", new BigDecimal("130.00")),
            Map.entry("Classic Pedicure", new BigDecimal("100.00")),
            Map.entry("Nail Extensions", new BigDecimal("220.00")),
            Map.entry("Nail Art", new BigDecimal("30.00")),
            Map.entry("Nail Repair", new BigDecimal("25.00")),

            // Beauty Salon
            Map.entry("Facial Treatment", new BigDecimal("180.00")),
            Map.entry("Eyebrow Shaping", new BigDecimal("50.00")),
            Map.entry("Eyelash Extensions", new BigDecimal("250.00")),
            Map.entry("Makeup", new BigDecimal("200.00")),
            Map.entry("Skin Treatment", new BigDecimal("220.00")),

            // Spa & Wellness
            Map.entry("Swedish Massage", new BigDecimal("180.00")),
            Map.entry("Deep Tissue Massage", new BigDecimal("220.00")),
            Map.entry("Aromatherapy", new BigDecimal("190.00")),
            Map.entry("Body Scrub", new BigDecimal("170.00")),
            Map.entry("Hot Stone Massage", new BigDecimal("250.00"))
    );

    private static final int[][] SERVICE_DURATIONS = {
            {30, 45, 60, 30, 45},
            {45, 60, 90, 60, 75},
            {60, 75, 120, 30, 45},
            {30, 60, 90, 60, 45},
            {45, 90, 120, 45, 60}
    };

    private static final List<String> SERVICE_DESCRIPTIONS = List.of(
            "A professional treatment performed by an experienced specialist.",
            "A premium service using carefully selected professional products.",
            "A personalized experience tailored to your preferences.",
            "An express treatment designed for convenience and quality.",
            "A high-quality treatment designed to deliver excellent results.");

    private static final short[] REVIEW_RATINGS = {5, 4, 5, 3, 5, 4, 2, 5, 4, 1};

    private static final List<String> REVIEW_COMMENTS = List.of(
            "Excellent service and very welcoming atmosphere. Will definitely come back!",
            "Very professional staff and great attention to detail.",
            "Clean studio, punctual appointment, and wonderful results.",
            "Good overall experience, though the wait time was slightly longer than expected.",
            "Loved the outcome! The specialist listened carefully to what I wanted.",
            "Friendly team and high-quality products used throughout the session.",
            "Decent service, reasonable prices, convenient location.",
            "Highly recommended! Easily one of the best places in town.",
            "Relaxing environment and skilled professionals. Exceeded my expectations.",
            "Average experience this time, might try a different service next visit.",
            "Super happy with the result and the helpful advice I received.",
            "Smooth booking process and top-notch execution from start to finish.");

    private final UserRepository userRepository;
    private final UserService userService;
    private final CategoryRepository categoryRepository;
    private final BusinessRepository businessRepository;
    private final ServiceTypeRepository serviceTypeRepository;
    private final ServiceItemRepository serviceItemRepository;
    private final EmployeeRepository employeeRepository;
    private final WorkScheduleRepository workScheduleRepository;
    private final AppointmentRepository appointmentRepository;
    private final UnavailableSlotRepository unavailableSlotRepository;
    private final ReviewRepository reviewRepository;

    private int userCounter = 0;

    @Override
    @Transactional
    public void run(String... args) {

        if (businessRepository.count() > 0) {
            log.info("Businesses already exist. Skipping data seeding.");
            return;
        }

        log.info("Starting development data seeding...");

        Map<String, Category> categoriesByName = seedCategories();
        Map<String, List<ServiceType>> serviceTypesByCategory =
                seedServiceTypes(categoriesByName);

        List<User> clients = seedClients(10);

        User client1 = clients.get(0);
        User client2 = clients.get(1);
        User client3 = clients.get(2);

        User multiOwner = null;

        LocalDate nextMonday = LocalDate.now(ZONE)
                .with(TemporalAdjusters.next(DayOfWeek.MONDAY));

        LocalDate pastAnchorMonday = nextMonday.minusWeeks(2);

        List<Employee> allEmployees = new ArrayList<>();

        for (int i = 0; i < TOTAL_BUSINESSES; i++) {

            User owner;

            // Preserve the multi-business ownership structure.
            if (i < 4) {
                if (multiOwner == null) {
                    multiOwner = seedUser(
                            "Owner", "Business1", "owner1@setora.test");
                }
                owner = multiOwner;
            } else if (i < 8) {
                owner = client1;
            } else if (i < 12) {
                owner = client2;
            } else if (i < 16) {
                owner = client3;
            } else {
                owner = seedUser(
                        "Owner",
                        "Business" + (i + 1),
                        "owner" + (i + 1) + "@setora.test");
            }

            String categoryName =
                    BUSINESS_CATEGORIES.get(i % BUSINESS_CATEGORIES.size());

            Business business = seedBusiness(
                    owner,
                    categoriesByName.get(categoryName),
                    i);

            List<ServiceItem> services = seedServices(
                    business,
                    serviceTypesByCategory.get(categoryName),
                    i);

            List<Employee> employees = new ArrayList<>();

            employees.add(seedEmployee(
                    business,
                    seedEmployeeUser(i * EMPLOYEES_PER_BUSINESS),
                    Set.of(services.get(0), services.get(1), services.get(2)),
                    LocalTime.of(9, 0),
                    LocalTime.of(17, 0),
                    0));

            employees.add(seedEmployee(
                    business,
                    seedEmployeeUser(i * EMPLOYEES_PER_BUSINESS + 1),
                    Set.of(services.get(1), services.get(2), services.get(3)),
                    LocalTime.of(10, 0),
                    LocalTime.of(18, 0),
                    1));

            employees.add(seedEmployee(
                    business,
                    seedEmployeeUser(i * EMPLOYEES_PER_BUSINESS + 2),
                    Set.of(services.get(2), services.get(3), services.get(4)),
                    LocalTime.of(8, 0),
                    LocalTime.of(16, 0),
                    2));

            allEmployees.addAll(employees);

            List<Appointment> pastAppointments = new ArrayList<>();

            // Three past appointments per employee.
            for (int employeeIndex = 0;
                 employeeIndex < employees.size();
                 employeeIndex++) {

                Employee employee = employees.get(employeeIndex);

                List<ServiceItem> employeeServices =
                        employee.getServiceItems().stream().toList();

                for (int appointmentIndex = 0;
                     appointmentIndex < 3;
                     appointmentIndex++) {

                    LocalDate appointmentDate = pastAnchorMonday
                            .minusWeeks(appointmentIndex)
                            .plusDays(employeeIndex);

                    LocalTime appointmentTime = switch (appointmentIndex) {
                        case 0 -> LocalTime.of(10, 0);
                        case 1 -> LocalTime.of(11, 0);
                        default -> LocalTime.of(14, 0);
                    };

                    ServiceItem service = employeeServices.get(
                            appointmentIndex % employeeServices.size());

                    User client = clients.get(
                            (i + employeeIndex + appointmentIndex) % clients.size());

                    Appointment appointment = seedAppointment(
                            client,
                            employee,
                            service,
                            appointmentDate,
                            appointmentTime,
                            AppointmentStatus.CONFIRMED);

                    pastAppointments.add(appointment);
                }

                // One upcoming appointment per employee.
                ServiceItem upcomingService = employeeServices.get(0);

                LocalTime upcomingTime = switch (employeeIndex) {
                    case 0 -> LocalTime.of(10, 0);
                    case 1 -> LocalTime.of(11, 0);
                    default -> LocalTime.of(9, 0);
                };

                seedAppointment(
                        clients.get((i + employeeIndex) % clients.size()),
                        employee,
                        upcomingService,
                        nextMonday,
                        upcomingTime,
                        AppointmentStatus.CONFIRMED);
            }

            // Eight reviews per business, each linked to a past appointment.
            seedBusinessReviews(clients, pastAppointments, i);
        }

        // Recurring lunch breaks and one specific unavailable slot per employee.
        seedUnavailableSlots(allEmployees);

        log.info("Development data seeding completed.");
        log.info("Categories: {}", categoryRepository.count());
        log.info("Service types: {}", serviceTypeRepository.count());
        log.info("Businesses: {}", businessRepository.count());
        log.info("Services: {}", serviceItemRepository.count());
        log.info("Employees: {}", employeeRepository.count());
        log.info("Appointments: {}", appointmentRepository.count());
        log.info("Reviews: {}", reviewRepository.count());
        log.info("Work schedules: {}", workScheduleRepository.count());
        log.info("Unavailable slots: {}", unavailableSlotRepository.count());
        log.info("Users: {}", userRepository.count());
    }

    private Map<String, Category> seedCategories() {

        Map<String, Category> categories = new LinkedHashMap<>();

        for (String name : CATEGORY_SERVICE_TYPES.keySet()) {
            Category category = new Category();
            category.setName(name);
            categories.put(name, categoryRepository.save(category));
        }

        return categories;
    }

    private Map<String, List<ServiceType>> seedServiceTypes(
            Map<String, Category> categoriesByName) {

        Map<String, List<ServiceType>> serviceTypesByCategory =
                new LinkedHashMap<>();

        for (Map.Entry<String, List<String>> entry
                : CATEGORY_SERVICE_TYPES.entrySet()) {

            Category category = categoriesByName.get(entry.getKey());
            List<ServiceType> types = new ArrayList<>();

            for (String typeName : entry.getValue()) {
                ServiceType serviceType = new ServiceType();
                serviceType.setCategory(category);
                serviceType.setName(typeName);
                types.add(serviceTypeRepository.save(serviceType));
            }

            serviceTypesByCategory.put(entry.getKey(), types);
        }

        return serviceTypesByCategory;
    }

    private User seedUser(
            String surname,
            String firstname,
            String email) {

        userCounter++;

        CreateUserRequestDto request = new CreateUserRequestDto(
                firstname,
                surname,
                firstname,
                email,
                String.format("070000%04d", userCounter),
                "#nr1Password");

        UserResponseDto response = userService.createUser(request);

        return userRepository.findById(response.id())
                .orElseThrow(() -> new IllegalStateException(
                        "Seeded user could not be found: " + email));
    }

    private User seedEmployeeUser(int index) {

        return seedUser(
                SURNAMES.get(index % SURNAMES.size()),
                FIRST_NAMES.get(index % FIRST_NAMES.size()),
                "employee" + (index + 1) + "@setora.test");
    }

    private List<User> seedClients(int count) {

        List<User> clients = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            clients.add(seedUser(
                    SURNAMES.get((i + 5) % SURNAMES.size()),
                    FIRST_NAMES.get((i + 5) % FIRST_NAMES.size()),
                    "client" + (i + 1) + "@setora.test"));
        }

        return clients;
    }

    private Business seedBusiness(
            User owner,
            Category category,
            int index) {

        Business business = new Business();

        int locationIndex = index / BUSINESSES_PER_LOCATION;
        int businessNumber = index + 1;

        String name = BUSINESS_NAMES.get(index)
                + " " + LOCATIONS.get(locationIndex);

        String slug = name.toLowerCase().replace(" ", "-");

        int streetNumber = 10 + (index % BUSINESSES_PER_LOCATION) * 3;

        business.setOwner(owner);
        owner.setRole(UserRole.ADMIN);
        business.setCategory(category);
        business.setName(name);
        business.setEmail("contact" + businessNumber + "@setora.test");
        business.setSlug(slug);
        business.setDescription(
                BUSINESS_DESCRIPTIONS.get(index % BUSINESS_DESCRIPTIONS.size()));

        business.setLocation(new Location(
                LOCATIONS.get(locationIndex),
                ADDRESSES.get(locationIndex) + " " + streetNumber,
                POSTAL_CODES.get(locationIndex),
                "RO",
                COORDINATES[locationIndex][0],
                COORDINATES[locationIndex][1]));

        business.setPhone(String.format("0264%06d", 100000 + index));
        business.setTimezone(ZONE);

        String imagePath = index < 12
                ? "/uploads/businesses/business" + (index + 1) + ".png"
                : null;

        business.setPhotoUrls(
                imagePath != null ? new String[]{imagePath} : new String[0]
        );

        business.setThumbnailUrl(imagePath);

        return businessRepository.save(business);
    }

    private List<ServiceItem> seedServices(
            Business business,
            List<ServiceType> serviceTypes,
            int businessIndex) {

        int[] durations =
                SERVICE_DURATIONS[businessIndex % SERVICE_DURATIONS.length];

        List<ServiceItem> services = new ArrayList<>();

        for (int i = 0; i < SERVICES_PER_BUSINESS; i++) {

            ServiceItem service = new ServiceItem();

            service.setBusiness(business);
            service.setServiceType(serviceTypes.get(i));
            service.setName(serviceTypes.get(i).getName());
            service.setDescription(
                    SERVICE_DESCRIPTIONS.get((i + businessIndex)
                            % SERVICE_DESCRIPTIONS.size()));
            service.setPrice(SERVICE_PRICES.get(serviceTypes.get(i).getName()));
            service.setDurationMinutes(durations[i]);

            services.add(serviceItemRepository.save(service));
        }

        return services;
    }

    private Employee seedEmployee(
            Business business,
            User user,
            Set<ServiceItem> serviceItems,
            LocalTime from,
            LocalTime to,
            int employeeIndex) {

        Employee employee = new Employee();

        employee.setBusiness(business);
        employee.setUser(user);
        employee.getServiceItems().addAll(serviceItems);

        employee = employeeRepository.save(employee);

        List<WorkSchedule> schedules = new ArrayList<>();

        for (DayOfWeek day : WORK_DAYS) {

            WorkSchedule schedule = new WorkSchedule();

            int offsetMinutes =
                    (day.getValue() + employeeIndex) % 2 == 0 ? 30 : 0;

            schedule.setEmployee(employee);
            schedule.setDayOfWeek(day);
            schedule.setInterval(new TimeInterval(
                    from.plusMinutes(offsetMinutes),
                    to.plusMinutes(offsetMinutes)));

            schedules.add(schedule);
        }

        workScheduleRepository.saveAll(schedules);

        return employee;
    }

    private Appointment seedAppointment(
            User client,
            Employee employee,
            ServiceItem serviceItem,
            LocalDate date,
            LocalTime at,
            AppointmentStatus status) {

        Instant start = date.atTime(at).atZone(ZONE).toInstant();

        Instant end = start.plus(
                Duration.ofMinutes(serviceItem.getDurationMinutes()));

        Appointment appointment = new Appointment();

        appointment.setClient(client);
        appointment.setEmployee(employee);
        appointment.setServiceItem(serviceItem);
        appointment.setInterval(new DateTimeInterval(start, end));
        appointment.setStatus(status);
        appointment.setPriceAtAppointment(serviceItem.getPrice());

        return appointmentRepository.save(appointment);
    }

    private void seedBusinessReviews(
            List<User> clients,
            List<Appointment> pastAppointments,
            int businessIndex) {

        for (int r = 0; r < REVIEWS_PER_BUSINESS; r++) {

            Appointment appointment = pastAppointments.get(r);

            User client = appointment.getClient();

            Instant appointmentEnd = appointment.getInterval().getStart()
                    .plus(Duration.ofMinutes(
                            appointment.getServiceItem().getDurationMinutes()));

            Instant publishedAt = appointmentEnd.plus(
                    Duration.ofHours(2 + (r % 48)));

            short rating = REVIEW_RATINGS[
                    (businessIndex + r) % REVIEW_RATINGS.length];

            String content = (r % 6 == 5)
                    ? null
                    : REVIEW_COMMENTS.get(
                    (businessIndex + r) % REVIEW_COMMENTS.size());

            seedReview(client, appointment, rating, content, publishedAt);
        }
    }

    private void seedReview(
            User client,
            Appointment appointment,
            short rating,
            String content,
            Instant publishedAt) {

        Review review = new Review();

        review.setUser(client);
        review.setAppointment(appointment);
        review.setRating(rating);
        review.setContent(content);
        review.setPublishedAt(publishedAt);

        reviewRepository.save(review);
    }

    private void seedUnavailableSlots(List<Employee> employees) {

        LocalDate nextWednesday = LocalDate.now(ZONE)
                .with(TemporalAdjusters.next(DayOfWeek.WEDNESDAY));

        for (Employee employee : employees) {

            // Recurring lunch breaks, Monday through Friday.
            for (DayOfWeek day : WORK_DAYS) {

                seedUnavailableSlot(
                        employee,
                        UnavailableType.BREAK,
                        "Lunch break",
                        null,
                        day,
                        LocalTime.of(13, 0),
                        LocalTime.of(14, 0));
            }

            // One specific unavailable slot.
            seedUnavailableSlot(
                    employee,
                    UnavailableType.BLOCKED,
                    "Personal appointment",
                    nextWednesday,
                    null,
                    LocalTime.of(15, 0),
                    LocalTime.of(16, 0));
        }
    }

    private void seedUnavailableSlot(
            Employee employee,
            UnavailableType type,
            String reason,
            LocalDate date,
            DayOfWeek dayOfWeek,
            LocalTime from,
            LocalTime to) {

        UnavailableSlot slot = new UnavailableSlot();

        slot.setEmployee(employee);
        slot.setType(type);
        slot.setReason(reason);
        slot.setSpecificDate(date);
        slot.setDayOfWeek(dayOfWeek);
        slot.setInterval(new TimeInterval(from, to));

        unavailableSlotRepository.save(slot);
    }
}
